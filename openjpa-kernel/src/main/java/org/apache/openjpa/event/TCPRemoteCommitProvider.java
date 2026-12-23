/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.openjpa.event;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.security.PrivilegedActionException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import org.apache.commons.pool2.BasePooledObjectFactory;
import org.apache.commons.pool2.PooledObject;
import org.apache.commons.pool2.impl.DefaultPooledObject;
import org.apache.commons.pool2.impl.GenericObjectPool;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.apache.openjpa.lib.conf.Configurable;
import org.apache.openjpa.lib.log.Log;
import org.apache.openjpa.lib.util.Localizer;
import org.apache.openjpa.lib.util.StringUtil;
import org.apache.openjpa.util.GeneralException;
import org.apache.openjpa.util.InternalException;
import org.apache.openjpa.util.Serialization;
import org.apache.openjpa.util.UserException;

/**
 * TCP-based implementation of {@link RemoteCommitProvider} that
 * listens for object modifications and propagates those changes to
 * other RemoteCommitProviders over TCP sockets.
 *
 * @author Brian Leair
 * @author Patrick Linskey
 * @since 0.2.5.0
 */
public class TCPRemoteCommitProvider extends AbstractRemoteCommitProvider {
    private static final int DEFAULT_PORT = 5636;

    protected static final Localizer s_loc = Localizer.forPackage(TCPRemoteCommitProvider.class);
    private static long s_idSequence = System.currentTimeMillis();

    // A map of listen ports to listeners in this JVM. We might
    // want to look into allowing same port, different interface --
    // that is not currently possible in a single JVM.
    private static final Map<String, TCPPortListener> s_portListenerMap = new HashMap<>();

    private final long _id;
    private final Set<InetAddress> localAddresses;
    private InetAddress _bindAddress = null;
    private byte[] _localhost;
    protected int _port = DEFAULT_PORT;
    private int _maxTotal = 2;
    private int _maxIdle = 2;
    private int _recoveryTimeMillis = 15000;
    private boolean _restrictToPeers = true;
    private int _maxReceiveConnections = 100;
    private TCPPortListener _listener;
    private final BroadcastQueue _broadcastQueue = new BroadcastQueue();
    private final List<BroadcastWorkerThread> _broadcastThreads = Collections.synchronizedList(new LinkedList<>());

    protected List<HostAddress> _addresses = new ArrayList<>();
    protected final ReentrantLock _addressesLock;

    /**
     * Snapshot of the IP addresses of the peers in {@link #_addresses}, read by the listener without taking
     * {@link #_addressesLock}, which is held while sending to the peers.
     */
    private volatile Set<InetAddress> _peerAddresses = Set.of();

    public TCPRemoteCommitProvider() throws UnknownHostException {
        // obtain a unique ID.
        synchronized (TCPRemoteCommitProvider.class) {
            _id = s_idSequence++;
        }

        InetAddress local = InetAddress.getLocalHost();
        Set<InetAddress> temp;
        // cache the local IP addresses.
        try {
            temp = NetworkInterface.networkInterfaces()
                    .flatMap(NetworkInterface::inetAddresses)
                    .collect(Collectors.toUnmodifiableSet());
        } catch (SocketException se) {
            temp = Set.of(local);
        }
        localAddresses = temp;

        // cache our own IP address.
        _localhost = local.getAddress();

        _addressesLock = new ReentrantLock();
        setNumBroadcastThreads(2);
    }

    /**
     * Set address this provider should listen on. Set once only.
     *
     * @param address address this provider should listen on
     */
    public void setBindAddress(final String address) throws UnknownHostException {
        InetAddress addr = InetAddress.getByName(address);
        if (!localAddresses.contains(addr)) {
            throw new UserException(s_loc.get("tcp-address-notself", addr));
        }
        _bindAddress = addr;
        _localhost = addr.getAddress();
    }

    /**
     * @return the port that this provider should listen on.
     */
    public int getPort() {
        return _port;
    }

    /**
     * Set the port that this provider should listen on. Set once only.
     *
     * @param port the port that this provider should listen on
     */
    public void setPort(final int port) {
        _port = port;
    }

    /**
     * Set the number of milliseconds to wait before retrying to reconnect to a peer after it becomes unreachable.
     *
     * @param recoverytime the number of milliseconds to wait before retrying to reconnect to a peer after it becomes
     * unreachable
     */
    public void setRecoveryTimeMillis(final int recoverytime) {
        _recoveryTimeMillis = recoverytime;
    }

    /**
     * @return the number of milliseconds to wait before retrying to reconnect to a peer after it becomes unreachable.
     */
    public int getRecoveryTimeMillis() {
        return _recoveryTimeMillis;
    }

    /**
     * Set whether incoming connections are only accepted from the configured peers (see
     * {@link #setAddresses(String)}) and from this host. Defaults to <code>true</code>.
     *
     * @param restrictToPeers whether incoming connections are only accepted from the configured peers and this host
     */
    public void setRestrictToPeers(final boolean restrictToPeers) {
        _restrictToPeers = restrictToPeers;
    }

    /**
     * @return whether incoming connections are only accepted from the configured peers and from this host.
     */
    public boolean isRestrictToPeers() {
        return _restrictToPeers;
    }

    /**
     * Set the maximum number of incoming connections that are received from peers simultaneously. Further connections
     * are closed until a receiving connection ends. A value of 0 or less means no limit. Defaults to 100.
     *
     * @param maxReceiveConnections the maximum number of incoming connections that are received simultaneously
     */
    public void setMaxReceiveConnections(final int maxReceiveConnections) {
        _maxReceiveConnections = maxReceiveConnections;
    }

    /**
     * @return the maximum number of incoming connections that are received from peers simultaneously.
     */
    public int getMaxReceiveConnections() {
        return _maxReceiveConnections;
    }

    /**
     * Set the maximum number of sockets that this provider can simultaneously open to each peer in the cluster.
     *
     * @param maxActive the maximum total number of sockets that this provider can simultaneously open to each peer in
     * the cluster.     * @deprecated please use {@link TCPRemoteCommitProvider#setMaxTotal(int)} instead
     */
    @Deprecated
    public void setMaxActive(final int maxActive) {
        log.warn("This method should not be used");
        _maxTotal = maxActive;
    }

    /**
     * Set the maximum total number of sockets that this provider can simultaneously open to each peer in the cluster.
     *
     * @param maxTotal the maximum total number of sockets that this provider can simultaneously open to each peer in
     * the cluster.
     */
    public void setMaxTotal(final int maxTotal) {
        _maxTotal = maxTotal;
    }

    /**
     * @return the maximum number of sockets that this provider can simultaneously open to each peer in the cluster.
     */
    public int getMaxTotal() {
        return _maxTotal;
    }

    /**
     * Set the number of idle sockets that this provider can keep open to each peer in the cluster.
     *
     * @param maxIdle the number of idle sockets that this provider can keep open to each peer in the cluster
     */
    public void setMaxIdle(final int maxIdle) {
        _maxIdle = maxIdle;
    }

    /**
     * @return the number of idle sockets that this provider can keep open to each peer in the cluster.
     */
    public int getMaxIdle() {
        return _maxIdle;
    }

    /**
     * Set the number of worker threads that are used for transmitting packets to peers in the cluster.
     *
     * @param numBroadcastThreads the number of worker threads that are used for transmitting packets to peers in the
     * cluster
     */
    public void setNumBroadcastThreads(final int numBroadcastThreads) {
        synchronized (_broadcastThreads) {
            int cur = _broadcastThreads.size();
            if (cur > numBroadcastThreads) {
                // Notify the extra worker threads so they stop themselves
                // Threads will not end until they send another pk.
                for (int i = numBroadcastThreads; i < cur; i++) {
                    BroadcastWorkerThread worker = _broadcastThreads.remove(0);
                    worker.setRunning(false);
                }
            } else if (cur < numBroadcastThreads) {
                // Create additional worker threads
                for (int i = cur; i < numBroadcastThreads; i++) {
                    BroadcastWorkerThread wt = new BroadcastWorkerThread();
                    wt.setDaemon(true);
                    wt.start();
                    _broadcastThreads.add(wt);
                }
            }
        }
    }

    /**
     * @return the number of worker threads that are used for transmitting packets to peers in the cluster.
     */
    public int getNumBroadcastThreads() {
        return _broadcastThreads.size();
    }

    /**
     * Sets the list of addresses of peers to which this provider will send events to.
     * The peers are semicolon-separated <code>names</code> list in the form of "myhost1:portA;myhost2:portB".
     *
     * @param names the list of addresses of peers to which this provider will send events to
     * @throws UnknownHostException in case peer name cannot be resolved
     */
    public void setAddresses(final String names) throws UnknownHostException {
        // NYI. Could look for equivalence of addresses and avoid changing those that didn't change.

        _addressesLock.lock();
        try {
            _addresses.forEach(HostAddress::close);

            String[] toks = StringUtil.split(names, ";", 0);
            _addresses = new ArrayList<>(toks.length);

            for (String host : toks) {
                HostAddress newAddress = new HostAddress(host);
                if (newAddress._addrPort == _port && localAddresses.contains(newAddress._address)) {
                    // This string matches the hostname for for ourselves, we
                    // don't actually need to send ourselves messages.
                    if (log.isTraceEnabled()) {
                        log.trace(s_loc.get("tcp-address-asself", newAddress.toString()));
                    }
                } else {
                    _addresses.add(newAddress);
                    if (log.isTraceEnabled()) {
                        log.trace(s_loc.get("tcp-address-set", newAddress.toString()));
                    }
                }
            }
        } finally {
            addressesChanged();
            _addressesLock.unlock();
        }
    }

    /**
     * Updates the addresses from which incoming connections are accepted. Must be invoked, while holding
     * {@link #_addressesLock}, whenever {@link #_addresses} has been changed.
     */
    protected void addressesChanged() {
        _peerAddresses = _addresses.stream().map(HostAddress::getAddress).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Whether this provider accepts an incoming connection from the given address. Connections from this host are
     * always accepted; connections from other hosts only if they are one of the configured peers, unless
     * {@link #setRestrictToPeers(boolean) RestrictToPeers} is turned off. The port of the peers is not considered, as
     * the peers connect from arbitrary local ports.
     *
     * @param address the address of the remote end of the incoming connection
     * @return <code>true</code> if the connection is accepted
     */
    protected boolean acceptsConnectionFrom(final InetAddress address) {
        // localAddresses only holds the interface addresses, such as 127.0.0.1, while all of 127.0.0.0/8 is
        // loopback; it also falls back to the local host address alone if the interfaces cannot be listed
        return !_restrictToPeers
                || address.isLoopbackAddress()
                || localAddresses.contains(address)
                || _peerAddresses.contains(address);
    }

    /**
     * Whether this provider can refresh its addresses when a connection from an unknown host arrives, see
     * {@link #refreshAddresses(long)}. Defaults to <code>false</code>.
     *
     * @return <code>true</code> if {@link #refreshAddresses(long)} may find further peers
     */
    protected boolean refreshesAddressesOnDemand() {
        return false;
    }

    /**
     * Refreshes the addresses of the peers before a connection from an unknown host is rejected. It is invoked on
     * the thread receiving that connection, not on the thread accepting connections, and only if
     * {@link #refreshesAddressesOnDemand()} returns <code>true</code>.
     *
     * @param acceptedNanos the {@link System#nanoTime()} at which the connection was accepted; a refresh started
     * later already covers this connection
     */
    protected void refreshAddresses(final long acceptedNanos) {
        // no-op
    }

    // ---------- Configurable implementation ----------

    /**
     * Subclasses that need to perform actions in
     * {@link Configurable#endConfiguration} must invoke this method.
     */
    @Override
    public void endConfiguration() {
        super.endConfiguration();
        synchronized (s_portListenerMap) {
            // see if a listener exists for this port.
            String key = getAddress(_bindAddress, _port);
            _listener = s_portListenerMap.get(key);

            if (_listener == null || (!_listener.isRunning() && _listener._port == _port)) {
                try {
                    _listener = new TCPPortListener(_port, _bindAddress, log);
                    // register before listening, so that no connection is
                    // rejected for lack of a provider allowing it
                    _listener.addProvider(this);
                    _listener.listen();
                    s_portListenerMap.put(key, _listener);
                } catch (Exception e) {
                    throw new GeneralException(s_loc.get("tcp-init-exception", key), e).setFatal(true);
                }
            } else if (_listener.isRunning()) {
                if (_listener._port != _port) {
                    // this really shouldn't be able to happen.
                    throw new GeneralException(s_loc.get("tcp-not-equal", key)).setFatal(true);
                }
                _listener.addProvider(this);
            } else {
                throw new InternalException(s_loc.get("tcp-listener-broken"));
            }
        }

        _addressesLock.lock();
        try {
            _addresses.forEach(curAddress -> {
                curAddress.setMaxTotal(_maxTotal);
                curAddress.setMaxIdle(_maxIdle);
            });
        } finally {
            _addressesLock.unlock();
        }
    }

    // ---------- RemoteCommitProvider implementation ----------

    // pre 3.3.4    = <no version number transmitted>
    // 3.3 Preview  = 0x1428acfd;
    // 3.4          = 0x1428acff;
    private static final long PROTOCOL_VERSION = 0x1428acff;

    @Override
    public void broadcast(final RemoteCommitEvent event) {
        // build a packet notifying other JVMs of object changes.
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ObjectOutputStream oos = new ObjectOutputStream(baos)) {

            oos.writeLong(PROTOCOL_VERSION);
            oos.writeLong(_id);
            oos.writeInt(_port);
            oos.writeObject(_localhost);
            oos.writeObject(event);
            oos.flush();

            byte[] bytes = baos.toByteArray();
            baos.close();
            if (_broadcastThreads.isEmpty()) {
                sendUpdatePacket(bytes);
            } else {
                _broadcastQueue.addPacket(bytes);
            }
        } catch (IOException ioe) {
            if (log.isWarnEnabled()) {
                log.warn(s_loc.get("tcp-payload-create-error"), ioe);
            }
        }
    }

    /**
     * Sends a change notification packet to other machines in this
     * provider cluster.
     */
    private void sendUpdatePacket(final byte[] bytes) {
        _addressesLock.lock();
        try {
            _addresses.forEach(address -> address.sendUpdatePacket(bytes));
        } finally {
            _addressesLock.unlock();
        }
    }

    @Override
    public void close() {
        if (_listener != null) {
            _listener.removeProvider(this);
        }

        // Remove Broadcast Threads then close sockets.
        _broadcastQueue.close();

        // Wait for _broadcastThreads to get cleaned up.
        while (!_broadcastThreads.isEmpty()) {
            try {
                Thread.sleep(500);
            } catch (InterruptedException ie) {
                // Ignore.
            }
        }

        _addressesLock.lock();
        try {
            _addresses.forEach(HostAddress::close);
        } finally {
            _addressesLock.unlock();
        }
    }

    /**
     * Utility class to hold messages to be sent. This
     * allows calls to broadcast () to return without
     * waiting for the send to complete.
     */
    private static class BroadcastQueue {

        private final LinkedList<byte[]> _packetQueue = new LinkedList<>();
        private boolean _closed = false;

        public synchronized void close() {
            _closed = true;
            notifyAll();
        }

        public synchronized boolean isClosed() {
            return _closed;
        }

        public synchronized void addPacket(final byte[] bytes) {
            _packetQueue.addLast(bytes);
            notify();
        }

        /**
         * @return the bytes defining the packet to process, or
         * <code>null</code> if the queue is empty.
         */
        public synchronized byte[] removePacket() throws InterruptedException {
            // only wait if the queue is still open. This allows processing
            // of events in the queue to continue, while avoiding sleeping
            // during shutdown.
            while (!_closed && _packetQueue.isEmpty()) {
                wait();
            }
            if (_packetQueue.isEmpty()) {
                return null;
            } else {
                return _packetQueue.removeFirst();
            }
        }
    }

    /**
     * Threads to broadcast packets placed in the {@link BroadcastQueue}.
     */
    private class BroadcastWorkerThread extends Thread {

        private boolean _keepRunning = true;

        @Override
        public void run() {
            while (_keepRunning) {
                try {
                    // This will block until there is a packet to send, or
                    // until the queue is closed.
                    byte[] bytes = _broadcastQueue.removePacket();
                    if (bytes != null) {
                        sendUpdatePacket(bytes);
                    } else if (_broadcastQueue.isClosed()) {
                        _keepRunning = false;
                    }
                } catch (InterruptedException e) {
                    // End the thread.
                    break;
                }
            }
            remove();
        }

        public void setRunning(final boolean keepRunning) {
            _keepRunning = keepRunning;
        }

        private void remove() {
            _broadcastThreads.remove(this);
        }
    }

    /**
     * Responsible for listening for incoming packets and processing them.
     */
    private static final class TCPPortListener implements Runnable {

        private final Log _log;
        private ServerSocket _receiveSocket;
        private Thread _acceptThread;
        private final Set<Thread> _receiverThreads = ConcurrentHashMap.newKeySet();
        private final Set<TCPRemoteCommitProvider> _providers = new HashSet<>();

        /**
         * Cache the local IP address
         */
        private final byte[] _selfAddress;

        /**
         * The port that this listener should listen on. Configured
         * by TCPRemoteCommitProvider.
         */
        private int _port;

        /**
         * Should be set to <code>true</code> once the listener is listening.
         */
        private boolean _isRunning = false;

        /**
         * Construct a new TCPPortListener configured to use the specified port.
         */
        private TCPPortListener(final int port, final InetAddress bindAddr, final Log log) throws IOException {
            _port = port;
            _log = log;
            _receiveSocket = new ServerSocket(_port, 50, bindAddr);
            _selfAddress = bindAddr == null ? InetAddress.getLocalHost().getAddress() : bindAddr.getAddress();

            if (_log.isTraceEnabled()) {
                _log.info(s_loc.get("tcp-start-listener", String.valueOf(_port)));
            }
        }

        private void listen() {
            _acceptThread = new Thread(this);
            _acceptThread.setDaemon(true);
            _acceptThread.start();
        }

        /**
         * All providers added here will be notified of any incoming provider messages. There will be one of these per
         * BrokerFactory in a given JVM.
         * {@link TCPRemoteCommitProvider#endConfiguration} invokes <code>addProvider</code> with <code>this</code> upon
         * completion of configuration.
         */
        private void addProvider(final TCPRemoteCommitProvider provider) {
            synchronized (_providers) {
                _providers.add(provider);
            }
        }

        /**
         * Remove a provider from the list of providers to notify of commit events.
         */
        private synchronized void removeProvider(final TCPRemoteCommitProvider provider) {
            synchronized (_providers) {
                _providers.remove(provider);

                // if the provider list is empty, shut down the thread.
                if (_providers.isEmpty()) {
                    _isRunning = false;
                    try {
                        _receiveSocket.close();
                    } catch (IOException ioe) {
                        if (_log.isWarnEnabled()) {
                            _log.warn(s_loc.get("tcp-close-error"), ioe);
                        }
                    }
                    _acceptThread.interrupt();
                }
            }
        }

        private boolean isRunning() {
            synchronized (_providers) {
                return _isRunning;
            }
        }

        @Override
        public void run() {
            synchronized (_providers) {
                _isRunning = true;
            }

            Socket s = null;
            while (_isRunning) {
                try {
                    s = null;
                    // Block, waiting to accept new connection from a peer
                    s = _receiveSocket.accept();
                    if (_log.isTraceEnabled()) {
                        _log.trace(s_loc.get("tcp-received-connection", getAddress(s)));
                    }
                    long acceptedNanos = System.nanoTime();
                    Admission admission = admit(s);
                    if (admission == Admission.REJECTED) {
                        closeRejected(s);
                        continue;
                    }
                    ReceiveSocketHandler sh =
                            new ReceiveSocketHandler(s, admission == Admission.UNKNOWN_HOST, acceptedNanos);
                    Thread receiverThread = new Thread(sh);
                    receiverThread.setDaemon(true);
                    // add before starting, the thread removes itself when it is done
                    _receiverThreads.add(receiverThread);
                    receiverThread.start();
                } catch (Exception e) {
                    if (e instanceof PrivilegedActionException priv) {
                        e = priv.getException();
                    }
                    if (!(e instanceof SocketException) || _isRunning) {
                        if (_log.isWarnEnabled()) {
                            _log.warn(s_loc.get("tcp-accept-error"), e);
                        }
                    }

                    // Nominal case (InterruptedException) because close ()
                    // calls _acceptThread.interrupt ();
                    try {
                        if (s != null) {
                            s.close();
                        }
                    } catch (Exception ee) {
                        if (_log.isWarnEnabled()) {
                            _log.warn(s_loc.get("tcp-close-error"), e);
                        }
                    }
                }
            }

            // We are done listening. Interrupt any worker threads.
            _receiverThreads.forEach(Thread::interrupt);

            synchronized (_providers) {
                try {
                    if (_isRunning) {
                        _receiveSocket.close();
                    }
                } catch (Exception e) {
                    if (_log.isWarnEnabled()) {
                        _log.warn(s_loc.get("tcp-close-error"), e);
                    }
                }
                _isRunning = false;
                if (_log.isTraceEnabled()) {
                    _log.trace(s_loc.get("tcp-close-listener", _port + ""));
                }
            }
        }

        /**
         * The outcome of the check of an incoming connection on the accept thread.
         */
        private enum Admission {
            /** The connection is closed. */
            REJECTED,
            /** The connection comes from this host or a known peer. */
            PEER,
            /**
             * The connection comes from an unknown host; it is only received if a refresh of the addresses finds
             * the host, see {@link ReceiveSocketHandler#isPeerAfterRefresh()}.
             */
            UNKNOWN_HOST
        }

        private List<TCPRemoteCommitProvider> providers() {
            synchronized (_providers) {
                return List.copyOf(_providers);
            }
        }

        /**
         * Whether an incoming connection is accepted. As the listener is shared by all providers listening on the
         * same port, a connection is accepted if any of them accepts the remote address, and the most permissive
         * limit of receiving connections applies. This runs on the accept thread, so it must not block.
         *
         */
        private Admission admit(final Socket s) {
            List<TCPRemoteCommitProvider> providers = providers();

            InetAddress remote = s.getInetAddress();
            boolean knownPeer = providers.stream().anyMatch(provider -> provider.acceptsConnectionFrom(remote));
            if (!knownPeer && providers.stream().noneMatch(TCPRemoteCommitProvider::refreshesAddressesOnDemand)) {
                warnNotPeer(s);
                return Admission.REJECTED;
            }

            int maxReceivers = 0;
            for (TCPRemoteCommitProvider provider : providers) {
                if (provider._maxReceiveConnections <= 0) {
                    maxReceivers = 0;
                    break;
                }
                maxReceivers = Math.max(maxReceivers, provider._maxReceiveConnections);
            }
            if (maxReceivers > 0 && _receiverThreads.size() >= maxReceivers) {
                if (_log.isWarnEnabled()) {
                    _log.warn(s_loc.get("tcp-reject-limit", getAddress(s), String.valueOf(maxReceivers)));
                }
                return Admission.REJECTED;
            }
            return knownPeer ? Admission.PEER : Admission.UNKNOWN_HOST;
        }

        private void warnNotPeer(final Socket s) {
            if (_log.isWarnEnabled()) {
                _log.warn(s_loc.get("tcp-reject-not-peer", getAddress(s)));
            }
        }

        private void closeRejected(final Socket s) {
            try {
                s.close();
            } catch (IOException e) {
                if (_log.isWarnEnabled()) {
                    _log.warn(s_loc.get("tcp-close-socket-error", getAddress(s)), e);
                }
            }
        }

        /**
         * Utility class that acts as a worker thread to receive Events
         * from broadcasters.
         */
        private final class ReceiveSocketHandler implements Runnable {

            private InputStream _in;
            private Socket _s;
            private final boolean _refreshPeers;
            private final long _acceptedNanos;

            private ReceiveSocketHandler(final Socket s, final boolean refreshPeers, final long acceptedNanos) {
                _refreshPeers = refreshPeers;
                _acceptedNanos = acceptedNanos;
                // We are the receiving end and we don't send any messages
                // back to the broadcaster. Turn off Nagle's so that
                // we will send ack packets without waiting.
                _s = s;
                try {
                    _s.setTcpNoDelay(true);
                    // detect peers that went away without closing the
                    // connection, so that they do not hold a receiving
                    // connection forever
                    _s.setKeepAlive(true);
                    _in = new BufferedInputStream(s.getInputStream());
                } catch (IOException ioe) {
                    if (_log.isInfoEnabled()) {
                        _log.info(s_loc.get("tcp-socket-option-error"), ioe);
                    }
                    _s = null;
                } catch (Exception e) {
                    if (_log.isWarnEnabled()) {
                        _log.warn(s_loc.get("tcp-receive-error"), e);
                    }
                    _s = null;
                }
            }

            @Override
            public void run() {
                try {
                    if (_s == null) {
                        return;
                    }
                    if (_refreshPeers && !isPeerAfterRefresh()) {
                        warnNotPeer(_s);
                    } else {
                        receive();
                    }
                    close();
                } finally {
                    _receiverThreads.remove(Thread.currentThread());
                }
            }

            /**
             * Whether the remote host of a connection from an unknown host is a peer after the providers that
             * support it refreshed their addresses. This runs on the receiver thread, as a refresh may block.
             */
            private boolean isPeerAfterRefresh() {
                InetAddress remote = _s.getInetAddress();
                for (TCPRemoteCommitProvider provider : providers()) {
                    if (provider.refreshesAddressesOnDemand()) {
                        provider.refreshAddresses(_acceptedNanos);
                    }
                    if (provider.acceptsConnectionFrom(remote)) {
                        return true;
                    }
                }
                return false;
            }

            private void receive() {
                while (_isRunning && _s != null) {
                    try {
                        // This will block our thread, waiting to read
                        // the next Event-object-message.
                        handle(_in);
                    } catch (EOFException eof) {
                        // EOFException raised when peer is properly
                        // closing its end.
                        if (_log.isTraceEnabled()) {
                            _log.trace(s_loc.get("tcp-close-socket", getAddress(_s)));
                        }
                        break;
                    } catch (Throwable e) {
                        if (_log.isWarnEnabled()) {
                            _log.warn(s_loc.get("tcp-receive-error"), e);
                        }
                        break;
                    }
                }
            }

            private void close() {
                // We are done receiving on this socket and this worker
                // thread is terminating.
                try {
                    _in.close();
                    if (_s != null) {
                        _s.close();
                    }
                } catch (IOException e) {
                    _log.warn(s_loc.get("tcp-close-socket-error", getAddress(_s)), e);
                }
            }

            /**
             * Process an {@link InputStream} containing objects written
             * by {@link TCPRemoteCommitProvider#broadcast(RemoteCommitEvent)}.
             */
            private void handle(final InputStream in) throws IOException, ClassNotFoundException {
                // This will block waiting for the next
                ObjectInputStream ois = new Serialization.ClassResolvingObjectInputStream(in);

                long protocolVersion = ois.readLong();
                if (protocolVersion != PROTOCOL_VERSION) {
                    if (_log.isWarnEnabled()) {
                        _log.warn(s_loc.get("tcp-wrong-version-error", getAddress(_s)));
                        return;
                    }
                }

                long senderId = ois.readLong();
                int senderPort = ois.readInt();
                byte[] senderAddress = (byte[]) ois.readObject();
                RemoteCommitEvent rce = (RemoteCommitEvent) ois.readObject();
                if (_log.isTraceEnabled()) {
                    _log.trace(s_loc.get("tcp-received-event", getAddress(_s)));
                }

                boolean fromSelf = senderPort == _port && Arrays.equals(senderAddress, _selfAddress);
                synchronized (_providers) {
                    // bleair: We're iterating, but currenlty there can really
                    // only be a single provider.
                    _providers.stream()
                            .filter(provider -> senderId != provider._id || !fromSelf)
                            .forEach(provider -> provider.eventManager.fireEvent(rce));
                }
            }
        }
    }

    /**
     * Utility class to store an InetAddress and an int. Not using
     * InetSocketAddress because it's a JDK1.4 API. This also
     * provides a wrapper around the socket(s) associated with this address.
     */
    protected class HostAddress {

        protected InetAddress _address;
        protected int _addrPort;
        protected long _timeLastError; // millis
        protected boolean _isAvailable; // is peer thought to be up
        protected int _infosIssued = 0; // limit log entries

        protected final GenericObjectPool<Socket> _socketPool; // reusable open sockets

        /**
         * Construct a new host address from a string of the form "host:port" or of the form "host".
         * @param host host name
         */
        public HostAddress(final String host) throws UnknownHostException {
            int colon = host.indexOf(':');
            if (colon != -1) {
                _address = InetAddress.getByName(host.substring(0, colon));
                _addrPort = Integer.parseInt(host.substring(colon + 1));
            } else {
                _address = InetAddress.getByName(host);
                _addrPort = DEFAULT_PORT;
            }
            GenericObjectPoolConfig<Socket> cfg = new GenericObjectPoolConfig<>();
            cfg.setMaxTotal(_maxTotal);
            cfg.setBlockWhenExhausted(true);
            cfg.setMaxWait(Duration.ofMillis(-1L));
            // -1 max wait == as long as it takes
            _socketPool = new GenericObjectPool<>(new SocketPoolableObjectFactory(), cfg);
            _isAvailable = true;
        }

        protected void setMaxTotal(final int maxTotal) {
            _socketPool.setMaxTotal(maxTotal);
        }

        protected void setMaxIdle(final int maxIdle) {
            _socketPool.setMaxIdle(maxIdle);
        }

        public InetAddress getAddress() {
            return _address;
        }

        public int getPort() {
            return _addrPort;
        }

        public void close() {
            // Close the pool of sockets to this peer. This
            // will close all sockets in the pool.
            try {
                _socketPool.close();
            } catch (Exception e) {
                if (log.isWarnEnabled()) {
                    log.warn(s_loc.get("tcp-close-pool-error"), e);
                }
            }
        }

        protected void sendUpdatePacket(byte[] bytes) {
            if (!_isAvailable) {
                long now = System.currentTimeMillis();
                if (now - _timeLastError < _recoveryTimeMillis) {
                    // Not enough time has passed since the last error
                    return;
                }
            }
            Socket s = null;
            try {
                s = getSocket();
                OutputStream os = s.getOutputStream();
                os.write(bytes);
                os.flush();

                if (log.isTraceEnabled()) {
                    log.trace(s_loc.get("tcp-sent-update", toString(), String.valueOf(s.getLocalPort())));
                }
                _isAvailable = true;
                _infosIssued = 0;
                // Return the socket to the pool; the socket is
                // still good.
                returnSocket(s);
            } catch (Exception e) {
                // There has been a problem sending to the peer.
                // The OS socket that was being used is can no longer
                // be used.
                if (s != null) {
                    this.closeSocket(s);
                }
                this.clearAllSockets();

                if (_isAvailable) {
                    // Log a warning, the peer was up and has now gone down
                    if (log.isWarnEnabled()) {
                        log.warn(s_loc.get("tcp-send-error", toString()), e);
                    }
                    _isAvailable = false;
                    // Once enough time has passed we will log another warning
                    _timeLastError = System.currentTimeMillis();
                } else {
                    long now = System.currentTimeMillis();
                    if (now - _timeLastError > _recoveryTimeMillis) {
                        if (_infosIssued < 5) {
                            // Enough time has passed, and peer is still down
                            _timeLastError = System.currentTimeMillis();
                            // We were trying to reestablish the connection,
                            // but we failed again. Log a message, but
                            // lower severity. This log will occur periodically
                            // for 5 times until the peer comes back.
                            if (log.isInfoEnabled()) {
                                log.info(s_loc.get("tcp-send-still-error", toString()), e);
                            }
                            _infosIssued++;
                        }
                    }
                }
            }
        }

        protected Socket getSocket() throws Exception {
            return _socketPool.borrowObject();
        }

        protected void returnSocket(final Socket s) throws Exception {
            _socketPool.returnObject(s);
        }

        protected void clearAllSockets() {
            _socketPool.clear();
        }

        protected void closeSocket(final Socket s) {
            // All sockets come from the pool.
            // This socket is no longer usable, so delete it from the
            // pool.
            try {
                _socketPool.invalidateObject(s);
            } catch (Exception e) {
            }
        }

        /**
         * Factory for pooled sockets.
         */
        protected class SocketPoolableObjectFactory extends BasePooledObjectFactory<Socket> {
            @Override
            public Socket create() throws Exception {
                Socket s = new Socket(_address, _addrPort, _bindAddress, 0); // system will pick up free local port
                if (log.isTraceEnabled()) {
                    log.trace(s_loc.get("tcp-open-connection", toString(), "" + s.getLocalPort()));
                }
                return s;
            }

            @Override
            public PooledObject<Socket> wrap(final Socket obj) {
                return new DefaultPooledObject<>(obj);
            }

            @Override
            public void destroyObject(final PooledObject<Socket> p) throws Exception {
                try (Socket s = p.getObject()) {
                    if (log.isTraceEnabled()) {
                        log.trace(s_loc.get("tcp-close-sending-socket", toString(), "" + s.getLocalPort()));
                    }
                } catch (Exception e) {
                    log.warn(s_loc.get("tcp-close-socket-error", toString()), e);
                }
            }
        }

        @Override
        public int hashCode() {
            int hash = 7;
            hash = 37 * hash + Objects.hashCode(this._address);
            hash = 37 * hash + this._addrPort;
            return hash;
        }

        @Override
        public boolean equals(final Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final HostAddress other = (HostAddress) obj;
            if (this._addrPort != other._addrPort) {
                return false;
            }
            return Objects.equals(this._address, other._address);
        }

        @Override
        public String toString() {
            return _address.getHostAddress() + ":" + _addrPort;
        }
    }

    private static String getAddress(final Socket s) {
        return getAddress(s.getInetAddress(), s.getPort());
    }

    private static String getAddress(final InetAddress inAddr, final int port) {
        String host = ""; // to bypass compiler error
        try {
            host = (inAddr == null ? InetAddress.getLocalHost() : inAddr).getHostAddress();
        } catch (UnknownHostException e) {
            // no-op
            // we will fail in constructor in case this code will throw
        }
        return host + ":" + port;
    }
}
