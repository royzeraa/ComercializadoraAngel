package com.example.comercializadoraangel.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.util.Log;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.comercializadoraangel.util.BarcodeUtils;
import com.example.comercializadoraangel.util.PasswordUtils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Pruebas de INTEGRACIÓN (y rendimiento): DBHelper con SQLite real en el celular/emulador.
 * Usan una base de datos APARTE ("BD_TEST_PRUEBAS.db"), así que no tocan los datos reales de la app.
 */
@RunWith(AndroidJUnit4.class)
public class DBHelperIntegrationTest {

    private static final String DB_TEST = "BD_TEST_PRUEBAS.db";
    private static final String[][] EJEMPLOS = {
            {"FS-001", "7801234500013"}, {"FS-002", "7801234500020"}, {"FD-001", "7801234500037"},
            {"QS-001", "7801234500044"}, {"QS-002", "7801234500051"}};

    private Context context;
    private DBHelper db;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(DB_TEST);
        db = new DBHelper(context, DB_TEST);
    }

    @After
    public void tearDown() {
        db.close();
        context.deleteDatabase(DB_TEST);
    }

    // ---------------- utilidades ----------------

    private Producto nuevoProducto(String sku, String barras, int stock) {
        Producto p = new Producto();
        p.skuCodigo = sku;
        p.codigoBarras = barras;
        p.nombre = "Producto " + sku;
        p.idCategoria = db.listarCategoriasActivas().get(0).idCategoria;
        p.stockActual = stock;
        p.stockMinimo = 1;
        return p;
    }

    private int crearProducto(String sku, String barras, int stock) {
        db.insertarProducto(nuevoProducto(sku, barras, stock));
        return db.buscarProductos(sku).get(0).idProducto;
    }

    private int stockDe(int idProducto) {
        return db.buscarProductoItemPorId(idProducto).stockActual;
    }

    private Movimiento movimiento(int idProducto, String tipo, int cantidad) {
        Movimiento m = new Movimiento();
        m.idProducto = idProducto;
        m.idUsuario = db.buscarUsuarioPorUsername("admin").idUsuario;
        m.tipo = tipo;
        m.cantidad = cantidad;
        m.fecha = "2026-11-27 10:00:00";
        return m;
    }

    // ---------------- CU-01: acceso ----------------

    @Test
    public void login_adminExisteYSuHashCoincideConAdmin123() {
        Usuario admin = db.buscarUsuarioPorUsername("admin");
        assertNotNull(admin);
        assertEquals(PasswordUtils.hash("admin123"), admin.passwordHash);
        assertEquals(1, admin.activo);
    }

    @Test
    public void login_usuarioInexistenteDevuelveNull() {
        assertNull(db.buscarUsuarioPorUsername("no_existe"));
    }

    // ---------------- CU-07: búsqueda por código de barras ----------------

    @Test
    public void productosDeEjemplo_tienenEan13Valido_yEstanAsociados() {
        for (String[] e : EJEMPLOS) {
            ProductoItem p = db.buscarProductoPorCodigo(e[1]);
            assertNotNull("No se encontró el producto con código " + e[1], p);
            assertEquals(e[0], p.skuCodigo);
            assertEquals(13, e[1].length());
            assertEquals(BarcodeUtils.digitoVerificador(e[1].substring(0, 12)), e[1].charAt(12) - '0');
        }
    }

    @Test
    public void buscarPorCodigo_inexistenteDevuelveNull() {
        assertNull(db.buscarProductoPorCodigo("07547294"));
        assertNull(db.buscarProductoPorCodigo(""));
        assertNull(db.buscarProductoPorCodigo(null));
    }

    @Test
    public void buscarPorCodigo_upcA12DigitosSeEncuentraComoEan13ConCero() {
        crearProducto("T-UPC", "0036000291452", 5);
        assertNotNull(db.buscarProductoPorCodigo("036000291452"));
    }

    @Test
    public void buscarPorCodigo_ean13ConCeroSeEncuentraComoUpcA() {
        crearProducto("T-UPC2", "036000291452", 5);
        assertNotNull(db.buscarProductoPorCodigo("0036000291452"));
    }

    @Test
    public void generarEan13Interno_esValidoYUnico() {
        String codigo = BarcodeUtils.generarEan13Interno(db, -1);
        assertNotNull(codigo);
        assertEquals(13, codigo.length());
        assertTrue(codigo.startsWith("2"));
        assertEquals(BarcodeUtils.digitoVerificador(codigo.substring(0, 12)), codigo.charAt(12) - '0');
        assertEquals(0, db.contarProductosPorBarras(codigo, -1));
    }

    // ---------------- CU-03: unicidad ----------------

    @Test
    public void codigoDeBarrasDuplicado_esRechazado() {
        crearProducto("T-001", "7809990000011", 1);
        assertEquals(1, db.contarProductosPorBarras("7809990000011", -1));
        try {
            db.insertarProducto(nuevoProducto("T-002", "7809990000011", 1));
            fail("Debía rechazar el código de barras duplicado");
        } catch (SQLiteConstraintException esperado) {
            // OK: la restricción UNIQUE de la base de datos lo impide
        }
    }

    @Test
    public void skuDuplicado_esDetectado() {
        crearProducto("T-SKU", null, 1);
        assertEquals(1, db.contarProductosPorSku("t-sku")); // no distingue mayúsculas
    }

    // ---------------- CU-04 / CU-05: movimientos de stock ----------------

    @Test
    public void entrada_aumentaElStock() {
        int id = crearProducto("T-ENT", null, 10);
        Movimiento m = movimiento(id, Movimiento.ENTRADA, 5);
        assertEquals(DBHelper.MOV_OK, db.registrarMovimiento(m));
        assertEquals(15, m.stockResultante);
        assertEquals(15, stockDe(id));
    }

    @Test
    public void salida_disminuyeElStock() {
        int id = crearProducto("T-SAL", null, 10);
        assertEquals(DBHelper.MOV_OK, db.registrarMovimiento(movimiento(id, Movimiento.SALIDA, 4)));
        assertEquals(6, stockDe(id));
    }

    @Test
    public void salidaMayorAlStock_esRechazadaYNoCambiaElStock() {
        int id = crearProducto("T-NEG", null, 3);
        assertEquals(DBHelper.MOV_STOCK_INSUFICIENTE,
                db.registrarMovimiento(movimiento(id, Movimiento.SALIDA, 4)));
        assertEquals(3, stockDe(id));
    }

    @Test
    public void movimientoConCantidadCeroONegativa_esRechazado() {
        int id = crearProducto("T-CERO", null, 3);
        assertEquals(DBHelper.MOV_ERROR_ALMACENAMIENTO,
                db.registrarMovimiento(movimiento(id, Movimiento.ENTRADA, 0)));
        assertEquals(DBHelper.MOV_ERROR_ALMACENAMIENTO,
                db.registrarMovimiento(movimiento(id, Movimiento.ENTRADA, -2)));
        assertEquals(3, stockDe(id));
    }

    @Test
    public void productoDeshabilitado_noAceptaMovimientos() {
        int id = crearProducto("T-INA", null, 3);
        db.deshabilitarProducto(id);
        assertEquals(DBHelper.MOV_PRODUCTO_INACTIVO,
                db.registrarMovimiento(movimiento(id, Movimiento.ENTRADA, 1)));
    }

    @Test
    public void productoInexistente_noAceptaMovimientos() {
        assertEquals(DBHelper.MOV_PRODUCTO_NO_ENCONTRADO,
                db.registrarMovimiento(movimiento(99999, Movimiento.ENTRADA, 1)));
    }

    // ---------------- Rendimiento ----------------

    @Test
    public void rendimiento_busquedaPorCodigoYListadoConCatalogoGrande() {
        final int total = 300;
        for (int i = 0; i < total; i++) {
            db.insertarProducto(nuevoProducto("PERF-" + i, "78099" + String.format("%08d", i), 10));
        }

        long inicio = System.nanoTime();
        for (int i = 0; i < 50; i++) {
            assertNotNull(db.buscarProductoPorCodigo("78099" + String.format("%08d", (i * 5) % total)));
        }
        double msPorBusqueda = (System.nanoTime() - inicio) / 1_000_000.0 / 50;

        inicio = System.nanoTime();
        int listados = db.buscarProductos("").size();
        double msListado = (System.nanoTime() - inicio) / 1_000_000.0;

        Log.i("PRUEBAS", "Rendimiento con " + (total + 5) + " productos: búsqueda por código = "
                + msPorBusqueda + " ms (promedio), listado completo = " + msListado + " ms");

        assertTrue("Listado incompleto: " + listados, listados >= total);
        assertTrue("Búsqueda por código muy lenta: " + msPorBusqueda + " ms", msPorBusqueda < 100);
        assertTrue("Listado muy lento: " + msListado + " ms", msListado < 1500);
    }
}
