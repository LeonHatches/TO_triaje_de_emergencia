package estructuras;

import estructuras.btree.BTree;
import estructuras.linkedlist.LinkedList;
import estructuras.treap.Treap;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.TreeSet;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class EstructurasTest {

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5, 6, 11})
    void btreeConservaOrdenYBusquedaTrasDivisionesYFusiones(int orden) {
        var btree = new BTree<Integer>(orden);
        var esperado = new TreeSet<Integer>();
        List<Integer> claves = new ArrayList<>(IntStream.range(0, 333).boxed().toList());
        var azar = new Random(19);
        btree.remove(-1);
        assertTrue(btree.isEmpty());
        assertNull(btree.search(-1));

        Collections.shuffle(claves, azar);
        for (int clave : claves) {
            btree.insert(clave);
            btree.insert(clave);
            esperado.add(clave);
        }
        assertContenido(esperado, btree);
        assertNull(btree.search(900));
        assertThrows(IllegalArgumentException.class, () -> new BTree<Integer>(2));

        Collections.shuffle(claves, azar);
        for (int clave : claves) {
            btree.remove(clave);
            btree.remove(clave);
            esperado.remove(clave);
            assertNull(btree.search(clave));
            assertContenido(esperado, btree);
        }
        assertTrue(btree.isEmpty());
    }

    private void assertContenido(TreeSet<Integer> esperado, BTree<Integer> btree) {
        var elementos = new ArrayList<Number>();
        btree.recorrerEnOrden(elementos::add);
        assertIterableEquals(esperado, elementos);
        for (Integer clave : esperado) {
            assertEquals(clave, btree.search(clave));
        }
    }

    @Test
    void btreeIdentificaDuplicadosPorComparacionYAdmiteClavesProyectadas() {
        var btree = new BTree<BigDecimal>(5);
        var clave = new BigDecimal("1.0");
        btree.insert(clave);
        btree.insert(new BigDecimal("1.00"));
        assertSame(clave, btree.search(BigDecimal.ONE));
        assertSame(clave, btree.buscarPorClave(valor -> valor.compareTo(BigDecimal.ONE)));
        btree.remove(new BigDecimal("1.000"));
        assertTrue(btree.isEmpty());
    }

    @Test
    void treapComparaBuscaYEliminaLaClaveSinDependerDeLaRaiz() {
        Comparator<Number> orden = Comparator.comparingInt(Number::intValue);
        var treap = new Treap<Integer>(orden);
        assertNull(treap.obtenerProximo());
        assertNull(treap.buscar(1));
        treap.eliminar(1);

        for (int n = 600; n > 0; n--) {
            treap.insertar(n);
            treap.insertar(n);
        }
        assertEquals(1, treap.obtenerProximo());
        assertEquals(371, treap.buscar(371));
        treap.eliminar(371);
        treap.eliminar(-1);
        var resultado = new ArrayList<Number>();
        treap.recorrerEnOrden(resultado::add);
        assertEquals(IntStream.rangeClosed(1, 600).filter(n -> n != 371).boxed().toList(), resultado);
        assertNull(treap.buscar(371));

        for (int n = 1; n <= 600; n++) {
            treap.eliminar(n);
        }
        assertNull(treap.obtenerProximo());
    }

    @Test
    void listaEnlazadaActualizaExtremosYRespetaContratoDelIterador() {
        var lista = new LinkedList<Integer>();
        assertFalse(lista.eliminar(12));
        assertThrows(NoSuchElementException.class, () -> lista.iterator().next());

        lista.agregarAlInicio(5);
        lista.agregarAlFinal(null);
        lista.agregarAlFinal(7);
        lista.agregarAlInicio(3);
        assertTrue(lista.eliminar(null));
        assertTrue(lista.eliminar(7));
        assertFalse(lista.eliminar(7));
        lista.agregarAlFinal(11);

        var valores = new ArrayList<Number>();
        lista.forEach(valores::add);
        assertEquals(List.of(3, 5, 11), valores);
        assertEquals(3, lista.getSize());
        assertTrue(lista.eliminar(3));
        assertTrue(lista.eliminar(5));
        assertTrue(lista.eliminar(11));

        lista.agregarAlFinal(13);
        var iterador = lista.iterator();
        assertEquals(13, iterador.next());
        assertFalse(iterador.hasNext());
        assertThrows(NoSuchElementException.class, iterador::next);
        assertEquals(1, lista.getSize());
    }
}
