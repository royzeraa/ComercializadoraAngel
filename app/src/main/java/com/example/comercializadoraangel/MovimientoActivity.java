
package com.example.comercializadoraangel;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.comercializadoraangel.data.DBHelper;
import com.example.comercializadoraangel.data.Movimiento;
import com.example.comercializadoraangel.data.ProductoItem;
import com.example.comercializadoraangel.data.Proveedor;
import com.example.comercializadoraangel.util.EscanerCodigo;
import com.example.comercializadoraangel.util.SessionManager;
import com.example.comercializadoraangel.util.UiUtils;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MovimientoActivity extends AppCompatActivity {

    public static final String EXTRA_TIPO = "tipo";
    public static final String EXTRA_ID_PRODUCTO = "id_producto";

    private DBHelper dbHelper;
    private SessionManager session;
    private EscanerCodigo escaner;
    private FirebaseFirestore firestore;

    // Administrador de conexión MQTT
    private MqttManager mqttManager;

    private boolean esEntrada;
    private ProductoItem producto;

    private TextInputLayout tilProducto, tilCantidad, tilMotivo;

    private TextInputEditText etProducto, etCantidad, etDocumento,
            etMotivo, etDestinatario, etObservacion;

    private MaterialCardView cardProducto;

    private TextView tvProductoNombre, tvProductoDetalle, tvProductoStock;

    private Spinner spProveedor;

    private MaterialButton btnVerFirebase;

    private final List<Proveedor> proveedores = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        session = new SessionManager(this);

        if (!session.haySesion() || !session.puedeRegistrarMovimientos()) {
            finish();
            return;
        }

        setContentView(R.layout.activity_movimiento);
        UiUtils.aplicarInsets(findViewById(R.id.main));

        dbHelper = new DBHelper(this);

        // Conexión con Firebase Firestore
        firestore = FirebaseFirestore.getInstance();

        // Inicializar conexión MQTT
        mqttManager = new MqttManager(this);

        mqttManager.setListener(new MqttManager.MqttListener() {

            @Override
            public void onConnected() {
                Log.d("MQTT", "Conexión establecida correctamente");
            }

            @Override
            public void onMessageReceived(String topic, String message) {
                Log.d("MQTT", "Mensaje recibido desde "
                        + topic + ": " + message);
            }

            @Override
            public void onError(String error) {
                Log.e("MQTT", "Error: " + error);
            }
        });

        // Conectar al broker MQTT
        mqttManager.conectar();

        esEntrada = !Movimiento.SALIDA.equals(
                getIntent().getStringExtra(EXTRA_TIPO));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(
                    esEntrada ? "Registrar entrada" : "Registrar salida");
        }

        tilProducto = findViewById(R.id.tilProducto);
        tilCantidad = findViewById(R.id.tilCantidad);
        tilMotivo = findViewById(R.id.tilMotivo);

        etProducto = findViewById(R.id.etProducto);
        etCantidad = findViewById(R.id.etCantidad);
        etDocumento = findViewById(R.id.etDocumento);
        etMotivo = findViewById(R.id.etMotivo);
        etDestinatario = findViewById(R.id.etDestinatario);
        etObservacion = findViewById(R.id.etObservacion);

        cardProducto = findViewById(R.id.cardProducto);

        tvProductoNombre = findViewById(R.id.tvProductoNombre);
        tvProductoDetalle = findViewById(R.id.tvProductoDetalle);
        tvProductoStock = findViewById(R.id.tvProductoStock);

        spProveedor = findViewById(R.id.spProveedor);

        MaterialButton btnBuscar =
                findViewById(R.id.btnBuscarProducto);

        MaterialButton btnConfirmar =
                findViewById(R.id.btnConfirmar);

        // NUEVO: botón para consultar movimientos de Firebase
        btnVerFirebase = findViewById(R.id.btnVerFirebase);

        findViewById(R.id.llEntrada).setVisibility(
                esEntrada ? View.VISIBLE : View.GONE);

        findViewById(R.id.llSalida).setVisibility(
                esEntrada ? View.GONE : View.VISIBLE);

        btnConfirmar.setText(
                esEntrada ? "Confirmar entrada" : "Confirmar salida");

        cargarProveedores();

        escaner = new EscanerCodigo(this,
                new EscanerCodigo.Listener() {

                    @Override
                    public void onCodigoLeido(String codigo) {
                        etProducto.setText(codigo);
                        buscarProducto();
                    }

                    @Override
                    public void onPermisoDenegado() {
                        UiUtils.mensaje(
                                findViewById(R.id.main),
                                "Sin permiso de cámara. Escriba el nombre, SKU o código del producto.");
                    }
                });

        tilProducto.setEndIconOnClickListener(
                v -> escaner.escanear());

        btnBuscar.setOnClickListener(
                v -> buscarProducto());

        etProducto.setOnEditorActionListener((v, actionId, event) -> {

            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {

                buscarProducto();
                return true;
            }

            return false;
        });

        btnConfirmar.setOnClickListener(
                v -> confirmar());

        // NUEVO: consultar los registros guardados en Firestore
        btnVerFirebase.setOnClickListener(
                v -> consultarMovimientosFirebase());

        int idPreseleccionado = getIntent().getIntExtra(
                EXTRA_ID_PRODUCTO, -1);

        if (idPreseleccionado != -1) {

            ProductoItem p =
                    dbHelper.buscarProductoItemPorId(idPreseleccionado);

            if (p != null) {
                seleccionarProducto(p);
            }
        }
    }

    private void cargarProveedores() {

        proveedores.clear();
        proveedores.addAll(dbHelper.listarProveedores());

        List<String> nombres = new ArrayList<>();
        nombres.add("Proveedor (opcional)");

        for (Proveedor p : proveedores) {
            nombres.add(p.razonSocial);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                nombres);

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spProveedor.setAdapter(adapter);
    }

    // ---------------- BUSCAR PRODUCTO ----------------

    private void buscarProducto() {

        tilProducto.setError(null);

        final String texto = UiUtils.texto(etProducto);

        if (texto.isEmpty()) {
            tilProducto.setError(
                    "Ingrese el nombre, SKU o código de barras");
            return;
        }

        ProductoItem exacto =
                dbHelper.buscarProductoPorCodigo(texto);

        if (exacto != null) {
            seleccionarProducto(exacto);
            return;
        }

        final List<ProductoItem> encontrados =
                dbHelper.buscarProductos(texto);

        if (encontrados.isEmpty()) {

            limpiarProducto();

            tilProducto.setError(
                    "Producto no encontrado. Intente buscar nuevamente");

        } else if (encontrados.size() == 1) {

            seleccionarProducto(encontrados.get(0));

        } else {

            String[] opciones = new String[encontrados.size()];

            for (int i = 0; i < opciones.length; i++) {

                ProductoItem p = encontrados.get(i);

                opciones[i] = p.nombre + " (" + p.skuCodigo + ")";
            }

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Seleccione el producto")
                    .setItems(opciones,
                            (d, which) ->
                                    seleccionarProducto(encontrados.get(which)))
                    .setNegativeButton("Cancelar", null)
                    .show();
        }
    }

    private void seleccionarProducto(ProductoItem p) {

        if (p.activo != 1) {

            limpiarProducto();

            tilProducto.setError(
                    "El producto \"" + p.nombre + "\" está deshabilitado");

            return;
        }

        tilProducto.setError(null);

        producto = p;

        etProducto.setText(p.nombre);

        mostrarProducto();
    }

    private void limpiarProducto() {

        producto = null;

        cardProducto.setVisibility(View.GONE);
    }

    private void mostrarProducto() {

        cardProducto.setVisibility(View.VISIBLE);

        tvProductoNombre.setText(producto.nombre);

        String ubicacion = producto.ubicacionFisica == null
                ? ""
                : "  ·  " + producto.ubicacionFisica;

        tvProductoDetalle.setText(
                "SKU: " + producto.skuCodigo
                        + "  ·  " + producto.nombreCategoria
                        + ubicacion);

        String estado = producto.estadoStock();

        boolean alerta =
                !ProductoItem.ESTADO_NORMAL.equals(estado);

        int fondo = MaterialColors.getColor(
                tvProductoStock,
                alerta
                        ? com.google.android.material.R.attr.colorErrorContainer
                        : com.google.android.material.R.attr.colorSecondaryContainer);

        int texto = MaterialColors.getColor(
                tvProductoStock,
                alerta
                        ? com.google.android.material.R.attr.colorOnErrorContainer
                        : com.google.android.material.R.attr.colorOnSecondaryContainer);

        tvProductoStock.setBackgroundTintList(
                ColorStateList.valueOf(fondo));

        tvProductoStock.setTextColor(texto);

        tvProductoStock.setText(
                (esEntrada ? "Stock actual: " : "Stock disponible: ")
                        + producto.stockActual
                        + " " + producto.unidadMedida
                        + "  ·  " + estado);
    }

    // ---------------- CONFIRMAR MOVIMIENTO ----------------

    private void confirmar() {

        tilProducto.setError(null);
        tilCantidad.setError(null);
        tilMotivo.setError(null);

        if (producto == null) {

            tilProducto.setError("Seleccione un producto");
            return;
        }

        ProductoItem actual =
                dbHelper.buscarProductoItemPorId(producto.idProducto);

        if (actual == null) {

            limpiarProducto();

            tilProducto.setError(
                    "Producto no encontrado. Intente buscar nuevamente");

            return;
        }

        producto = actual;

        mostrarProducto();

        int cantidad;

        try {
            cantidad = Integer.parseInt(
                    UiUtils.texto(etCantidad));
        } catch (NumberFormatException e) {
            cantidad = 0;
        }

        boolean valido = true;

        if (cantidad <= 0) {

            tilCantidad.setError(
                    "Ingrese una cantidad entera mayor que cero");

            valido = false;

        } else if (!esEntrada && cantidad > producto.stockActual) {

            tilCantidad.setError(
                    "Stock insuficiente. Disponible: "
                            + producto.stockActual
                            + " " + producto.unidadMedida);

            valido = false;
        }

        if (!esEntrada && UiUtils.texto(etMotivo).isEmpty()) {

            tilMotivo.setError(
                    "El motivo de la salida es obligatorio");

            valido = false;
        }

        if (!valido) {
            return;
        }

        Movimiento m = new Movimiento();

        m.idProducto = producto.idProducto;
        m.idUsuario = session.getIdUsuario();

        m.tipo = esEntrada
                ? Movimiento.ENTRADA
                : Movimiento.SALIDA;

        m.cantidad = cantidad;
        m.fecha = UiUtils.ahora();
        m.observacion = UiUtils.texto(etObservacion);

        if (esEntrada) {

            int posProveedor =
                    spProveedor.getSelectedItemPosition();

            m.idProveedor = posProveedor > 0
                    ? proveedores.get(posProveedor - 1).idProveedor
                    : 0;

            m.documento = UiUtils.texto(etDocumento);

        } else {

            m.motivo = UiUtils.texto(etMotivo);
            m.destinatario = UiUtils.texto(etDestinatario);
        }

        // Primero guarda el movimiento en SQLite.
        int resultado = dbHelper.registrarMovimiento(m);

        switch (resultado) {

            case DBHelper.MOV_OK:

                // Sincronizar movimiento con Firebase.
                sincronizarMovimientoFirebase(m);

                // Publicar movimiento mediante MQTT.
                publicarMovimientoMQTT(m);

                producto.stockActual = m.stockResultante;

                mostrarProducto();

                limpiarFormulario();

                UiUtils.mensaje(
                        findViewById(R.id.main),
                        (esEntrada
                                ? "Entrada registrada"
                                : "Salida registrada")
                                + ". Nuevo stock: "
                                + m.stockResultante
                                + " " + producto.unidadMedida);

                break;

            case DBHelper.MOV_STOCK_INSUFICIENTE:

                tilCantidad.setError(
                        "Stock insuficiente. No se registró la salida");

                actualizarStockMostrado();

                break;

            case DBHelper.MOV_PRODUCTO_INACTIVO:

                limpiarProducto();

                tilProducto.setError(
                        "El producto está deshabilitado");

                break;

            case DBHelper.MOV_PRODUCTO_NO_ENCONTRADO:

                limpiarProducto();

                tilProducto.setError(
                        "Producto no encontrado. Intente buscar nuevamente");

                break;

            default:

                UiUtils.mensaje(
                        findViewById(R.id.main),
                        "No se pudo guardar el movimiento. El stock permanece sin cambios.");

                actualizarStockMostrado();

                break;
        }
    }

    // ---------------- FIREBASE FIRESTORE ----------------

    private void sincronizarMovimientoFirebase(Movimiento m) {

        Map<String, Object> datos = new HashMap<>();

        datos.put("idProducto", m.idProducto);
        datos.put("nombreProducto", producto.nombre);
        datos.put("skuCodigo", producto.skuCodigo);
        datos.put("unidadMedida", producto.unidadMedida);

        datos.put("idUsuario", m.idUsuario);
        datos.put("tipo", m.tipo);
        datos.put("cantidad", m.cantidad);
        datos.put("fecha", m.fecha);

        datos.put("observacion", m.observacion);
        datos.put("stockResultante", m.stockResultante);

        datos.put("idProveedor", m.idProveedor);
        datos.put("documento", m.documento);

        datos.put("motivo", m.motivo);
        datos.put("destinatario", m.destinatario);

        datos.put("fechaSincronizacion",
                FieldValue.serverTimestamp());

        firestore.collection("movimientos_inventario")
                .add(datos)
                .addOnSuccessListener(documentReference -> {

                    Log.d(
                            "FIREBASE",
                            "Movimiento sincronizado: "
                                    + documentReference.getId());

                })
                .addOnFailureListener(e -> {

                    Log.e(
                            "FIREBASE",
                            "Error al sincronizar movimiento",
                            e);

                    UiUtils.mensaje(
                            findViewById(R.id.main),
                            "Movimiento guardado localmente, pero no se pudo sincronizar con Firebase");
                });
    }

    // ---------------- NUEVO: CONSULTAR FIREBASE ----------------

    private void consultarMovimientosFirebase() {

        btnVerFirebase.setEnabled(false);
        btnVerFirebase.setText("Consultando...");

        firestore.collection("movimientos_inventario")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {

                    btnVerFirebase.setEnabled(true);
                    btnVerFirebase.setText("Ver movimientos en Firebase");

                    List<String> movimientos = new ArrayList<>();

                    for (QueryDocumentSnapshot documento : queryDocumentSnapshots) {

                        String nombre = obtenerTexto(documento, "nombreProducto");
                        String sku = obtenerTexto(documento, "skuCodigo");
                        String tipo = obtenerTexto(documento, "tipo");
                        String fecha = obtenerTexto(documento, "fecha");
                        String unidad = obtenerTexto(documento, "unidadMedida");

                        String cantidad = obtenerTexto(documento, "cantidad");
                        String stock = obtenerTexto(documento, "stockResultante");

                        String observacion = obtenerTexto(documento, "observacion");

                        StringBuilder detalle = new StringBuilder();

                        detalle.append("Producto: ").append(nombre);
                        detalle.append("\nSKU: ").append(sku);
                        detalle.append("\nTipo: ").append(tipo);
                        detalle.append("\nCantidad: ").append(cantidad)
                                .append(" ").append(unidad);
                        detalle.append("\nStock resultante: ").append(stock);
                        detalle.append("\nFecha: ").append(fecha);

                        if (!observacion.isEmpty()) {
                            detalle.append("\nObservación: ").append(observacion);
                        }

                        movimientos.add(detalle.toString());
                    }

                    if (movimientos.isEmpty()) {

                        new MaterialAlertDialogBuilder(this)
                                .setTitle("Movimientos en Firebase")
                                .setMessage("No existen movimientos almacenados en Firebase.")
                                .setPositiveButton("Aceptar", null)
                                .show();

                        return;
                    }

                    String[] lista = movimientos.toArray(new String[0]);

                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Movimientos almacenados en Firebase ("
                                    + movimientos.size() + ")")
                            .setItems(lista, (dialog, which) -> {

                                // Mostrar el detalle del movimiento seleccionado
                                new MaterialAlertDialogBuilder(this)
                                        .setTitle("Detalle del movimiento")
                                        .setMessage(movimientos.get(which))
                                        .setPositiveButton("Cerrar", null)
                                        .show();
                            })
                            .setPositiveButton("Cerrar", null)
                            .show();

                    Log.d(
                            "FIREBASE",
                            "Movimientos recuperados: " + movimientos.size());
                })
                .addOnFailureListener(e -> {

                    btnVerFirebase.setEnabled(true);
                    btnVerFirebase.setText("Ver movimientos en Firebase");

                    Log.e(
                            "FIREBASE",
                            "Error al consultar movimientos",
                            e);

                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Error de Firebase")
                            .setMessage("No se pudieron recuperar los movimientos.\n\n"
                                    + e.getLocalizedMessage())
                            .setPositiveButton("Aceptar", null)
                            .show();
                });
    }

    // Convierte los valores recuperados de Firestore a texto
    private String obtenerTexto(
            QueryDocumentSnapshot documento,
            String campo) {

        Object valor = documento.get(campo);

        return valor == null ? "" : String.valueOf(valor);
    }

    // ---------------- PUBLICAR MOVIMIENTO MQTT ----------------

    private void publicarMovimientoMQTT(Movimiento m) {

        if (mqttManager == null) {
            Log.e("MQTT", "El administrador MQTT no está inicializado");
            return;
        }

        try {

            JSONObject datos = new JSONObject();

            datos.put("idProducto", m.idProducto);
            datos.put("nombreProducto", producto.nombre);
            datos.put("skuCodigo", producto.skuCodigo);
            datos.put("unidadMedida", producto.unidadMedida);

            datos.put("idUsuario", m.idUsuario);
            datos.put("tipo", m.tipo);
            datos.put("cantidad", m.cantidad);
            datos.put("fecha", m.fecha);

            datos.put("observacion", m.observacion);
            datos.put("stockResultante", m.stockResultante);

            datos.put("idProveedor", m.idProveedor);
            datos.put("documento", m.documento);

            datos.put("motivo", m.motivo);
            datos.put("destinatario", m.destinatario);

            String mensaje = datos.toString();

            mqttManager.publicar(mensaje);

            Log.d(
                    "MQTT",
                    "Movimiento enviado para publicación: " + mensaje);

        } catch (JSONException e) {

            Log.e("MQTT", "Error al crear mensaje JSON", e);
        }
    }

    // ---------------- ACTUALIZAR STOCK ----------------

    private void actualizarStockMostrado() {

        if (producto == null) {
            return;
        }

        ProductoItem p =
                dbHelper.buscarProductoItemPorId(producto.idProducto);

        if (p != null) {

            producto = p;

            mostrarProducto();
        }
    }

    // ---------------- LIMPIAR FORMULARIO ----------------

    private void limpiarFormulario() {

        etCantidad.setText("");
        etDocumento.setText("");
        etMotivo.setText("");
        etDestinatario.setText("");
        etObservacion.setText("");

        spProveedor.setSelection(0);
    }

    // ---------------- CERRAR CONEXIÓN MQTT ----------------

    @Override
    protected void onDestroy() {

        if (mqttManager != null) {
            mqttManager.desconectar();
        }

        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {

        finish();

        return true;
    }
}
