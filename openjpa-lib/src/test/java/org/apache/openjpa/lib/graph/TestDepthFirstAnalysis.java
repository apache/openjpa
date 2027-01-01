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
package org.apache.openjpa.lib.graph;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import org.apache.openjpa.lib.test.AbstractTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * <p>Tests the {@link DepthFirstAnalysis} type.</p>
 *
 * @author Abe White
 */
public class TestDepthFirstAnalysis extends AbstractTestCase {

    private DepthFirstAnalysis _dfa = null;

    @BeforeEach
    void setUp() {
        setUpGraph1();
    }

    public void setUpGraph1() {
        Graph graph = new Graph();
        Object node1 = new Object();
        Object node2 = new Object();
        Object node3 = new Object();
        Object node4 = new Object();
        graph.addNode(node1);
        graph.addNode(node2);
        graph.addNode(node3);
        graph.addNode(node4);
        graph.addEdge(new Edge(node1, node2, true));
        graph.addEdge(new Edge(node2, node3, true));
        graph.addEdge(new Edge(node3, node1, true));
        graph.addEdge(new Edge(node3, node4, true));
        graph.addEdge(new Edge(node2, node2, true));
        _dfa = new DepthFirstAnalysis(graph);
    }

    public void setUpGraph2() {
        Graph graph = new Graph();
        Integer node1 = 1;
        Integer node2 = 2;
        Integer node3 = 3;
        Integer node4 = 4;
        Integer node5 = 5;
        graph.addNode(node2); // has to be first node for testcase
        graph.addNode(node5);
        graph.addNode(node4);
        graph.addNode(node3);
        graph.addNode(node1);
        graph.addEdge(new Edge(node5, node4, true));
        graph.addEdge(new Edge(node4, node3, true));
        graph.addEdge(new Edge(node3, node3, true));
        graph.addEdge(new Edge(node3, node2, true));
        graph.addEdge(new Edge(node2, node5, true));
        graph.addEdge(new Edge(node2, node4, true));
        graph.addEdge(new Edge(node1, node4, true));
        _dfa = new DepthFirstAnalysis(graph);
    }

    @Test
    void nodeSorting() {
        Collection nodes = _dfa.getSortedNodes();
        assertEquals(4, nodes.size());

        int time = 0;
        Object node;
        for (Object o : nodes) {
            node = o;
            assertTrue(time <= _dfa.getFinishedTime(node));
            time = _dfa.getFinishedTime(node);
        }
    }

    /**
     * The nodes are added in an order that differs from the one of their hash codes.
     */
    @Test
    void independentNodesKeepInsertionOrder() {
        assertEquals(List.of(4, 2, 9, 1, 7, 3), new DepthFirstAnalysis(newTwoLevelGraph()).getSortedNodes());
    }

    @Test
    void nodeComparatorOnlyOrdersIndependentNodes() {
        DepthFirstAnalysis dfa = new DepthFirstAnalysis(newTwoLevelGraph());
        // odd nodes first; equal nodes keep the insertion order
        dfa.setNodeComparator(Comparator.comparingInt(node -> (Integer) node % 2 == 0 ? 1 : 0));
        assertEquals(List.of(9, 4, 2, 1, 7, 3), dfa.getSortedNodes());
    }

    @Test
    void insertionOrderAfterRemovedEdge() {
        Graph graph = new Graph();
        for (int node : new int[] {5, 3, 8, 1}) {
            graph.addNode(node);
        }
        Edge edge = new Edge(5, 3, true);
        graph.addEdge(edge);
        assertEquals(List.of(3, 8, 1, 5), new DepthFirstAnalysis(graph).getSortedNodes());

        graph.removeEdge(edge);
        graph.clearTraversal();
        assertEquals(List.of(5, 3, 8, 1), new DepthFirstAnalysis(graph).getSortedNodes());
    }

    /**
     * 1, 7 and 3 depend on 4, 2 and 9.
     */
    private Graph newTwoLevelGraph() {
        Graph graph = new Graph();
        for (int node : new int[] {1, 4, 7, 2, 3, 9}) {
            graph.addNode(node);
        }
        graph.addEdge(new Edge(1, 4, true));
        graph.addEdge(new Edge(7, 2, true));
        graph.addEdge(new Edge(3, 9, true));
        return graph;
    }

    @Test
    void edgeTyping() {
        Collection edges = _dfa.getEdges(Edge.TYPE_BACK);
        assertEquals(2, edges.size());
        Iterator itr = edges.iterator();
        Edge edge0 = (Edge) itr.next();
        Edge edge1 = (Edge) itr.next();
        assertTrue((edge0.getTo().equals(edge0.getFrom())) || edge1.getTo().equals(edge1.getFrom()));
    }

    @Test
    void backEdges() {
        setUpGraph2();
        Collection edges = _dfa.getEdges(Edge.TYPE_BACK);
        assertEquals(2, edges.size());
        Iterator itr = edges.iterator();
        Edge edge0 = (Edge) itr.next();
        Edge edge1 = (Edge) itr.next();
        if (edge0.getTo().equals(edge0.getFrom())) {
            assertTrue(edge0.getCycle() != null && edge0.getCycle().size() == 1);
            List cycle = edge1.getCycle();
            assertTrue(cycle != null && cycle.size() == 4);
            assertEquals(((Edge) cycle.get(0)).getFrom(), ((Edge) cycle.get(3)).getTo());
        } else if (edge1.getTo().equals(edge1.getFrom())) {
            assertTrue(edge1.getCycle() != null && edge1.getCycle().size() == 1);
            assertSame(edge1, edge1.getCycle());
            List cycle = edge0.getCycle();
            assertTrue(cycle != null && cycle.size() == 4);
            assertEquals(((Edge) cycle.get(0)).getFrom(), ((Edge) cycle.get(3)).getTo());
        } else {
            // should not happen
            fail();
        }
    }

    @Test
    void forwardEdges() {
        setUpGraph2();
        Collection edges = _dfa.getEdges(Edge.TYPE_FORWARD);
        assertEquals(2, edges.size());
        Iterator itr = edges.iterator();
        Edge edge0 = (Edge) itr.next();
        Edge edge1 = (Edge) itr.next();
        if (edge0.getCycle() == null) {
            List cycle = edge1.getCycle();
            assertTrue(cycle != null && cycle.size() == 3);
            assertEquals(((Edge) cycle.get(0)).getFrom(), ((Edge) cycle.get(2)).getTo());
        } else if (edge1.getCycle() == null) {
            List cycle = edge0.getCycle();
            assertTrue(cycle != null && cycle.size() == 3);
            assertEquals(((Edge) cycle.get(0)).getFrom(), ((Edge) cycle.get(2)).getTo());
        } else {
            // should not happen
            fail();
        }
    }
}
