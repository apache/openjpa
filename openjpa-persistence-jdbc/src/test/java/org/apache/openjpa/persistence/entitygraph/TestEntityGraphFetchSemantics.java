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
package org.apache.openjpa.persistence.entitygraph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Subgraph;

import org.apache.openjpa.enhance.PersistenceCapable;
import org.apache.openjpa.kernel.OpenJPAStateManager;
import org.apache.openjpa.meta.FieldMetaData;
import org.apache.openjpa.persistence.OpenJPAPersistence;
import org.apache.openjpa.persistence.OpenJPAQuery;
import org.apache.openjpa.persistence.test.SingleEMFTestCase;
import org.apache.openjpa.util.ImplHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the distinction the specification draws between a <em>fetch</em> graph and a <em>load</em> graph
 * (Jakarta Persistence 3.2, sections 3.8.1.1 and 3.8.1.2), expressed through the
 * {@code jakarta.persistence.fetchgraph} and {@code jakarta.persistence.loadgraph} hints on find and on query.
 * <p>
 * Both hints fetch every attribute the graph names. They differ in what they do with the attributes they do
 * not name: a load graph leaves them at their declared fetch behaviour, a fetch graph forces them lazy. That
 * suppression is what these tests are about, and it is <em>per path</em>: the specification still requires the
 * default fetch group of the entities reached by a graphed relation that has no subgraph, so suppression must
 * follow the path the graph walked rather than the type it landed on.
 * <p>
 * The load state is read from the state manager's loaded bit, the same non-brittle check
 * {@link TestEntityGraphFind} uses.
 */
class TestEntityGraphFetchSemantics extends SingleEMFTestCase {

    private static final int ORDER_ID = 1;
    private static final int PRIMARY_CUSTOMER_ID = 10;
    private static final int SECONDARY_CUSTOMER_ID = 20;

    @BeforeEach
    public void setUp() {
        setUp(FgOrder.class, FgItem.class, FgWeightedItem.class, FgCustomer.class, CLEAR_TABLES);
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            FgOrder order = new FgOrder(ORDER_ID, "REF-1", "rush it");
            order.setPrimary(new FgCustomer(PRIMARY_CUSTOMER_ID, "Ada", "gold"));
            order.setSecondary(new FgCustomer(SECONDARY_CUSTOMER_ID, "Bob", "silver"));
            em.persist(order.getPrimary());
            em.persist(order.getSecondary());
            order.getItems().add(new FgItem(100, "SKU-1", 3));
            order.getItems().add(new FgItem(101, "SKU-2", 5));
            em.persist(order);
            em.getTransaction().commit();
        }
    }

    private boolean isLoaded(Object entity, String attribute) {
        PersistenceCapable pc = ImplHelper.toPersistenceCapable(entity, emf.getConfiguration());
        assertNotNull(pc, "not a persistence capable instance");
        OpenJPAStateManager sm = (OpenJPAStateManager) pc.pcGetStateManager();
        assertNotNull(sm, "entity is not managed");
        FieldMetaData fmd = sm.getMetaData().getField(attribute);
        assertNotNull(fmd, "no such persistent attribute: " + attribute);
        return sm.getLoaded().get(fmd.getIndex());
    }

    /**
     * The baseline every assertion below leans on: with no graph at all, the eager basics of the root and of
     * the reachable customers are loaded and the lazy collection is not. Without this the fetch graph
     * assertions would have nothing to be different from.
     */
    @Test
    void withoutGraphEverythingEagerIsLoaded() {
        try (EntityManager em = emf.createEntityManager()) {
            FgOrder order = em.find(FgOrder.class, ORDER_ID);
            assertNotNull(order);
            assertTrue(isLoaded(order, "reference"), "reference is eager by default");
            assertTrue(isLoaded(order, "comment"), "comment is eager by default");
            assertFalse(isLoaded(order, "items"), "items is declared lazy");
            assertTrue(isLoaded(order.getPrimary(), "name"), "customer name is eager by default");
            assertTrue(isLoaded(order.getPrimary(), "tier"), "customer tier is eager by default");
        }
    }

    /**
     * A fetch graph replaces the default fetch group of the type it is rooted at: the basics it does not name
     * go lazy, the relation it names comes eager. This is the whole point of a fetch graph and what a load
     * graph deliberately does not do.
     */
    @Test
    void fetchGraphMakesUnNamedRootAttributesLazy() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertNotNull(order);
            assertEquals(ORDER_ID, order.getId());
            assertTrue(isLoaded(order, "reference"), "named by the graph, so fetched");
            assertFalse(isLoaded(order, "comment"), "not named by the fetch graph, so lazy");
            assertFalse(isLoaded(order, "primary"), "not named by the fetch graph, so lazy");
            assertFalse(isLoaded(order, "secondary"), "not named by the fetch graph, so lazy");
            assertFalse(isLoaded(order, "items"), "not named by the fetch graph, so lazy");
        }
    }

    /**
     * The primary key is always fetched with an entity and need never be named by a fetch graph.
     */
    @Test
    void fetchGraphAlwaysFetchesPrimaryKey() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertEquals(ORDER_ID, order.getId(), "primary key must be available without another round trip");
        }
    }

    /**
     * A load graph only augments: the basics it does not name keep the fetch behaviour they were declared
     * with. The same graph that turns {@code comment} lazy under fetchgraph must leave it loaded here.
     */
    @Test
    void loadGraphLeavesUnNamedRootAttributesAsDeclared() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.loadgraph", graph));
            assertNotNull(order);
            assertTrue(isLoaded(order, "reference"), "named by the graph, so fetched");
            assertTrue(isLoaded(order, "comment"), "a load graph must not force an eager attribute lazy");
            assertTrue(isLoaded(order, "primary"), "a load graph must not force an eager relation lazy");
            assertFalse(isLoaded(order, "items"), "items stays lazy, no graph and no declaration says otherwise");
        }
    }

    /**
     * The same graph under both hints, to put the two side by side in one place: only the fetch graph turns
     * the un-named eager attribute lazy.
     */
    @Test
    void sameGraphUnderBothHintsDiffers() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");

            FgOrder loaded = em.find(FgOrder.class, ORDER_ID, Map.of("jakarta.persistence.loadgraph", graph));
            assertTrue(isLoaded(loaded, "comment"), "load graph keeps it");

            em.clear();
            FgOrder fetched = em.find(FgOrder.class, ORDER_ID, Map.of("jakarta.persistence.fetchgraph", graph));
            assertFalse(isLoaded(fetched, "comment"), "fetch graph drops it");
        }
    }

    /**
     * A relation the fetch graph names but gives no subgraph for is fetched, and the entities it refers to
     * arrive <em>with their default fetch group intact</em> -- section 3.8.1.1 says the collection is fetched
     * "and the default fetch graphs of the referenced entities are fetched". So the customer reached this way
     * must still show both of its basics.
     */
    @Test
    void fetchGraphWithoutSubgraphKeepsTargetDefaultFetchGroup() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("primary");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertNotNull(order.getPrimary());
            assertTrue(isLoaded(order, "primary"), "named by the graph, so fetched");
            FgCustomer customer = order.getPrimary();
            assertTrue(isLoaded(customer, "name"), "no subgraph, so the default fetch group of the target applies");
            assertTrue(isLoaded(customer, "tier"), "no subgraph, so the default fetch group of the target applies");
        }
    }

    /**
     * A subgraph constrains the type it is declared for: under a fetch graph the attributes of that type which
     * the subgraph does not name go lazy.
     */
    @Test
    void fetchGraphSubgraphConstrainsTarget() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addSubgraph("primary", FgCustomer.class).addAttributeNodes("name");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertNotNull(order.getPrimary());
            FgCustomer customer = order.getPrimary();
            assertTrue(isLoaded(customer, "name"), "named by the subgraph, so fetched");
            assertFalse(isLoaded(customer, "tier"), "the subgraph constrains this type, so un-named is lazy");
        }
    }

    /**
     * The case that makes the path, not the type, the unit of suppression: {@code primary} has a subgraph and
     * {@code secondary} does not, and they are two instances of the same type. Keying on the type name would
     * constrain both.
     */
    @Test
    void fetchGraphConstrainsThePathNotTheType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addSubgraph("primary", FgCustomer.class).addAttributeNodes("name");
            graph.addAttributeNodes("secondary");

            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertNotNull(order.getPrimary());
            assertNotNull(order.getSecondary());
            assertEquals(PRIMARY_CUSTOMER_ID, order.getPrimary().getId());
            assertEquals(SECONDARY_CUSTOMER_ID, order.getSecondary().getId(),
                    "precondition: the two paths must land on different instances");

            assertTrue(isLoaded(order.getPrimary(), "name"));
            assertFalse(isLoaded(order.getPrimary(), "tier"),
                    "reached through a subgraph, so the subgraph constrains it");

            assertTrue(isLoaded(order.getSecondary(), "name"));
            assertTrue(isLoaded(order.getSecondary(), "tier"),
                    "reached without a subgraph, so the default fetch group still applies");
        }
    }

    /**
     * A plural attribute named without a subgraph fetches the collection and the default fetch group of its
     * elements, again because the graph constrains only the paths it spells out.
     */
    @Test
    void fetchGraphNamedCollectionKeepsElementDefaultFetchGroup() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("items");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertTrue(isLoaded(order, "items"), "named by the graph, so the collection is fetched");
            assertEquals(2, order.getItems().size());
            for (FgItem item : order.getItems()) {
                assertTrue(isLoaded(item, "sku"), "no subgraph, so the default fetch group of the element applies");
                assertTrue(isLoaded(item, "quantity"),
                        "no subgraph, so the default fetch group of the element applies");
            }
        }
    }

    /**
     * A subgraph on a plural attribute constrains the element type.
     */
    @Test
    void fetchGraphCollectionSubgraphConstrainsElements() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            Subgraph<FgItem> items = graph.addSubgraph("items", FgItem.class);
            items.addAttributeNodes("sku");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertEquals(2, order.getItems().size());
            for (FgItem item : order.getItems()) {
                assertTrue(isLoaded(item, "sku"), "named by the subgraph, so fetched");
                assertFalse(isLoaded(item, "quantity"), "the subgraph constrains this type, so un-named is lazy");
            }
        }
    }

    /**
     * A graph given to {@code find(EntityGraph, ...)} is a load graph by specification, never a fetch graph,
     * so an attribute it does not name must stay loaded.
     */
    @Test
    void findWithGraphOverloadIsAlwaysLoadGraph() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            FgOrder order = em.find(graph, ORDER_ID);
            assertNotNull(order);
            assertTrue(isLoaded(order, "reference"));
            assertTrue(isLoaded(order, "comment"), "the graph overload of find is a load graph");
        }
    }

    /**
     * The fetch graph semantics must hold on the query path too, not only on find.
     */
    @Test
    void queryFetchGraphMakesUnNamedAttributesLazy() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addSubgraph("primary", FgCustomer.class).addAttributeNodes("name");
            graph.addAttributeNodes("secondary");
            OpenJPAQuery<FgOrder> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT o FROM FgOrder o WHERE o.id = :id", FgOrder.class)
                      .setParameter("id", ORDER_ID)
                      .setHint("jakarta.persistence.fetchgraph", graph));
            List<FgOrder> orders = query.getResultList();
            assertEquals(1, orders.size());
            FgOrder order = orders.get(0);
            assertFalse(isLoaded(order, "comment"), "fetch graph on a query forces un-named lazy");
            assertFalse(isLoaded(order.getPrimary(), "tier"), "and the subgraph constrains the path it is on");
            assertTrue(isLoaded(order.getSecondary(), "tier"), "while a pathless relation keeps the default group");
        }
    }

    /**
     * The load graph semantics on the query path, as the control for the test above.
     */
    @Test
    void queryLoadGraphLeavesUnNamedAttributesLoaded() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addSubgraph("primary", FgCustomer.class).addAttributeNodes("name");
            graph.addAttributeNodes("secondary");
            OpenJPAQuery<FgOrder> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT o FROM FgOrder o WHERE o.id = :id", FgOrder.class)
                      .setParameter("id", ORDER_ID)
                      .setHint("jakarta.persistence.loadgraph", graph));
            List<FgOrder> orders = query.getResultList();
            assertEquals(1, orders.size());
            FgOrder order = orders.get(0);
            assertTrue(isLoaded(order, "comment"), "a load graph must not force an eager attribute lazy");
            assertTrue(isLoaded(order.getPrimary(), "tier"), "nor of a type it only names in passing");
            assertTrue(isLoaded(order.getSecondary(), "tier"));
        }
    }

    /**
     * A graph for {@link FgOrder} says nothing about {@link FgCustomer}, so a customer in the same result keeps
     * its default fetch group. Invisible on a single-entity query, which is why this needs a multi-select.
     */
    @Test
    void fetchGraphOnQueryDoesNotConstrainOtherSelectedTypes() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            OpenJPAQuery<Object[]> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT o, c FROM FgOrder o, FgCustomer c WHERE o.id = :id", Object[].class)
                      .setParameter("id", ORDER_ID)
                      .setHint("jakarta.persistence.fetchgraph", graph));
            List<Object[]> rows = query.getResultList();
            assertEquals(2, rows.size(), "the one order paired with each of the two customers");
            for (Object[] row : rows) {
                FgOrder order = (FgOrder) row[0];
                FgCustomer customer = (FgCustomer) row[1];
                assertFalse(isLoaded(order, "comment"),
                        "the type the graph is rooted at is constrained");
                assertTrue(isLoaded(customer, "name"),
                        "a type the graph says nothing about must keep its default fetch group");
                assertTrue(isLoaded(customer, "tier"),
                        "a type the graph says nothing about must keep its default fetch group");
            }
        }
    }

    /**
     * The converse of the test above, and the reason a query cannot be validated against a single type: the
     * graph is rooted at {@link FgCustomer}, which the query selects but which is not the type it was written
     * against. A fetch graph constrains the type it is rooted at wherever that type is fetched, so a graph
     * aimed at the second item of the select is a legitimate request rather than a mistake. The two selected
     * types are deliberately unrelated: were the customer reachable from the order by an eager relation it
     * would also be fetched along a path the graph does not name, which keeps its default fetch group and
     * would obscure what is being asserted here.
     */
    @Test
    void fetchGraphOnQueryConstrainsItsOwnTypeAmongSeveralSelected() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgCustomer> graph = em.createEntityGraph(FgCustomer.class);
            graph.addAttributeNodes("name");
            OpenJPAQuery<Object[]> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT c, i FROM FgCustomer c, FgItem i", Object[].class)
                      .setHint("jakarta.persistence.fetchgraph", graph));
            List<Object[]> rows = query.getResultList();
            assertEquals(4, rows.size(), "each of the two customers paired with each of the two items");
            for (Object[] row : rows) {
                FgCustomer customer = (FgCustomer) row[0];
                FgItem item = (FgItem) row[1];
                assertTrue(isLoaded(customer, "name"), "named by the graph, so fetched");
                assertFalse(isLoaded(customer, "tier"),
                        "the type the graph is rooted at is constrained, wherever the query selects it");
                assertTrue(isLoaded(item, "sku"),
                        "the other selected type is untouched by a graph rooted elsewhere");
                assertTrue(isLoaded(item, "quantity"),
                        "the other selected type is untouched by a graph rooted elsewhere");
            }
        }
    }

    /**
     * A fetch graph rooted at a type the query does not select at all constrains nothing. Reporting that as a
     * user error is not available on the query path, because a query has no single type to compare against --
     * a multi-select has several, a constructor or tuple query has none that is an entity -- so an unusable
     * graph is simply inert. The hint value itself is still validated, so a malformed value or an unknown graph
     * name does fail.
     */
    @Test
    void fetchGraphUnapplicableToQueryConstrainsNothing() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            OpenJPAQuery<FgCustomer> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT c FROM FgCustomer c ORDER BY c.id", FgCustomer.class)
                      .setHint("jakarta.persistence.fetchgraph", graph));
            List<FgCustomer> customers = query.getResultList();
            assertEquals(2, customers.size());
            for (FgCustomer customer : customers) {
                assertTrue(isLoaded(customer, "name"),
                        "a graph rooted at a type the query does not fetch leaves this type alone");
                assertTrue(isLoaded(customer, "tier"),
                        "a graph rooted at a type the query does not fetch leaves this type alone");
            }
        }
    }

    /**
     * The same on find(), where the graph is validated against the type being looked up, as the control for
     * the query case above.
     */
    @Test
    void fetchGraphOnFindConstrainsOnlyTheRootType() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertFalse(isLoaded(order, "comment"), "the root type is constrained");
            // reaching the customer through a path the graph does not name must leave it untouched
            assertTrue(isLoaded(order.getSecondary(), "tier"),
                    "the target of an un-named relation keeps its default fetch group");
        }
    }

    /**
     * A query holds one fetch plan for its whole life, so a second graph given to the same query must replace
     * the first rather than add to it. The two graphs here name different attributes of the same type, so what
     * the second one does not name has to go back to being lazy: an attribute left behind by the first graph
     * shows up as fetched state the second graph never asked for.
     */
    @Test
    void secondGraphHintReplacesTheFirst() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgCustomer> first = em.createEntityGraph(FgCustomer.class);
            first.addAttributeNodes("name");
            EntityGraph<FgCustomer> second = em.createEntityGraph(FgCustomer.class);
            second.addAttributeNodes("tier");
            OpenJPAQuery<FgCustomer> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT c FROM FgCustomer c ORDER BY c.id", FgCustomer.class));
            query.setHint("jakarta.persistence.fetchgraph", first);
            query.setHint("jakarta.persistence.fetchgraph", second);
            List<FgCustomer> customers = query.getResultList();
            assertEquals(2, customers.size());
            for (FgCustomer customer : customers) {
                assertTrue(isLoaded(customer, "tier"), "named by the graph that applies");
                assertFalse(isLoaded(customer, "name"),
                        "named only by the graph the second one replaced");
            }
        }
    }

    /**
     * The same when the second graph is a load graph: it must not inherit the fields of the fetch graph it
     * replaces, because those fields came from a graph that is no longer in effect.
     */
    @Test
    void loadGraphHintAfterFetchGraphReplacesIt() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgCustomer> fetchGraph = em.createEntityGraph(FgCustomer.class);
            fetchGraph.addAttributeNodes("name");
            EntityGraph<FgOrder> loadGraph = em.createEntityGraph(FgOrder.class);
            loadGraph.addAttributeNodes("reference");
            OpenJPAQuery<FgCustomer> query = OpenJPAPersistence.cast(
                    em.createQuery("SELECT c FROM FgCustomer c ORDER BY c.id", FgCustomer.class));
            query.setHint("jakarta.persistence.fetchgraph", fetchGraph);
            query.setHint("jakarta.persistence.loadgraph", loadGraph);
            List<FgCustomer> customers = query.getResultList();
            assertEquals(2, customers.size());
            for (FgCustomer customer : customers) {
                assertTrue(isLoaded(customer, "name"),
                        "the fetch graph is gone, so the default fetch group applies to this type again");
                assertTrue(isLoaded(customer, "tier"), "and so it does to this one");
            }
        }
    }

    /**
     * A fetch graph must not reach past the operation it was given to. The entity manager's own fetch plan is
     * the fallback for every later lookup, so a suppressed default fetch group left behind on it would make
     * unrelated finds silently return partially loaded entities.
     */
    @Test
    void fetchGraphDoesNotSuppressDefaultFetchGroupAfterwards() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertFalse(isLoaded(order, "comment"), "the graph must be applied");

            em.clear();
            FgOrder again = em.find(FgOrder.class, ORDER_ID);
            assertTrue(isLoaded(again, "comment"), "a later find must have its default fetch group back");
            assertTrue(isLoaded(again.getPrimary(), "tier"), "including for the types the graph constrained");
        }
    }

    /**
     * The query equivalent of the isolation check above.
     */
    @Test
    void queryFetchGraphDoesNotSuppressDefaultFetchGroupAfterwards() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            graph.addAttributeNodes("reference");
            List<FgOrder> orders = em.createQuery("SELECT o FROM FgOrder o", FgOrder.class)
                    .setHint("jakarta.persistence.fetchgraph", graph)
                    .getResultList();
            assertEquals(1, orders.size());
            assertFalse(isLoaded(orders.get(0), "comment"), "the graph must be applied");

            em.clear();
            FgOrder again = em.find(FgOrder.class, ORDER_ID);
            assertTrue(isLoaded(again, "comment"), "the entity manager fetch plan must be unchanged");
        }
    }

    /**
     * A fetch graph must constrain the type it reaches even where that type is spread over more than one
     * table. Reading the element type of {@code items} joins down to the subclass table, and it is in that join
     * that a fetch graph can leak. The eagerly fetched {@code approver} relation is the case that matters: its
     * foreign key lives on the base table, so the provider can read it in a second part of the same statement
     * even when the fetch group says it should not be read at all. Per the specification it must stay lazy,
     * because the graph that constrains {@link FgItem} says nothing about it.
     */
    @Test
    void fetchGraphConstrainsSubclassAttributes() {
        seedWeightedItem(102, "handle with care", PRIMARY_CUSTOMER_ID);
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            Subgraph<FgItem> items = graph.addSubgraph("items", FgItem.class);
            items.addAttributeNodes("sku");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertEquals(3, order.getItems().size());
            for (FgItem item : order.getItems()) {
                assertTrue(isLoaded(item, "sku"), "named by the subgraph, so fetched");
                assertFalse(isLoaded(item, "quantity"),
                        "the subgraph constrains this type, so un-named is lazy");
                if (item instanceof FgWeightedItem weighted) {
                    assertFalse(isLoaded(weighted, "note"),
                            "an un-named attribute of the subclass table must not leak in through the join");
                    assertFalse(isLoaded(weighted, "approver"),
                            "an eagerly declared relation on the subclass table must not leak in either");
                }
            }
        }
    }

    /**
     * The same subclass attributes under a load graph, where they must be fetched: a load graph adds to the
     * default fetch group and does not take away from it.
     */
    @Test
    void loadGraphKeepsSubclassAttributesLoaded() {
        seedWeightedItem(103, "fragile", SECONDARY_CUSTOMER_ID);
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<FgOrder> graph = em.createEntityGraph(FgOrder.class);
            Subgraph<FgItem> items = graph.addSubgraph("items", FgItem.class);
            items.addAttributeNodes("sku");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.loadgraph", graph));
            assertEquals(3, order.getItems().size());
            for (FgItem item : order.getItems()) {
                assertTrue(isLoaded(item, "quantity"), "a load graph does not suppress the default fetch group");
                if (item instanceof FgWeightedItem weighted) {
                    assertTrue(isLoaded(weighted, "note"), "including attributes that live on the subclass table");
                    assertTrue(isLoaded(weighted, "approver"), "nor an eagerly declared relation on it");
                }
            }
        }
    }

    /**
     * Adds a {@link FgWeightedItem} to the order, so that the collection holds both the base type and the
     * subclass and the read has to join down to the subclass table.
     */
    private void seedWeightedItem(int itemId, String note, int approverId) {
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            FgOrder order = em.find(FgOrder.class, ORDER_ID);
            FgCustomer approver = em.find(FgCustomer.class, approverId);
            order.getItems().add(new FgWeightedItem(itemId, "SKU-" + itemId, 7, note, approver));
            em.getTransaction().commit();
        }
    }

    /**
     * A named graph used through a hint carries the same semantics as a dynamic one, so the suppression is not
     * an artefact of how the graph was built.
     */
    @Test
    void fetchGraphFromAnnotationIsHonoured() {
        try (EntityManager em = emf.createEntityManager()) {
            EntityGraph<?> graph = em.getEntityGraph("fgOrderReferenceOnly");
            assertNotNull(graph, "named graph must be registered");
            FgOrder order = em.find(FgOrder.class, ORDER_ID,
                    Map.of("jakarta.persistence.fetchgraph", graph));
            assertTrue(isLoaded(order, "reference"));
            assertFalse(isLoaded(order, "comment"), "the named graph constrains the root just the same");
        }
    }
}
