package com.example.comercializadoraangel;

import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MqttActivity extends AppCompatActivity {

    private MqttManager mqttManager;

    private TextView tvEstadoMQTT;
    private TextView tvMensajesVacios;

    private EditText etMensajeMQTT;

    private Button btnConectarMQTT;
    private Button btnEnviarMQTT;

    private LinearLayout contenedorMensajes;

    private boolean conectado = false;
    private boolean actividadActiva = false;

    private static final String TOPIC =
            "comercializadoraangel/inventario";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_mqtt);

        actividadActiva = true;

        inicializarComponentes();
        configurarBotones();
        iniciarMQTT();
    }

    // Inicializar componentes del XML
    private void inicializarComponentes() {

        tvEstadoMQTT = findViewById(R.id.tvEstadoMQTT);
        tvMensajesVacios = findViewById(R.id.tvMensajesVacios);

        etMensajeMQTT = findViewById(R.id.etMensajeMQTT);

        btnConectarMQTT = findViewById(R.id.btnConectarMQTT);
        btnEnviarMQTT = findViewById(R.id.btnEnviarMQTT);

        contenedorMensajes =
                findViewById(R.id.contenedorMensajes);

        btnEnviarMQTT.setEnabled(false);
    }

    // Configurar botones
    private void configurarBotones() {

        // Botón para volver
        findViewById(R.id.btnVolver).setOnClickListener(v -> finish());

        // Botón para conectar nuevamente
        btnConectarMQTT.setOnClickListener(v -> {

            if (!conectado) {
                conectarMQTT();
            } else {
                Toast.makeText(
                        this,
                        "Ya estás conectado al broker",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        // Botón para enviar mensajes
        btnEnviarMQTT.setOnClickListener(v -> enviarMensaje());
    }

    // Inicializar administrador MQTT
    private void iniciarMQTT() {

        mqttManager = new MqttManager(this);

        mqttManager.setListener(new MqttManager.MqttListener() {

            @Override
            public void onConnected() {

                runOnUiThread(() -> {

                    if (!actividadActiva) return;

                    conectado = true;

                    actualizarEstado(
                            "CONECTADO AL BROKER MQTT",
                            true
                    );

                    btnConectarMQTT.setText("Conectado");

                    btnEnviarMQTT.setEnabled(true);

                    agregarMensaje(
                            "Sistema",
                            "Conexión establecida correctamente."
                    );
                });
            }

            @Override
            public void onMessageReceived(
                    String topic,
                    String message) {

                runOnUiThread(() -> {

                    if (!actividadActiva) return;

                    agregarMensaje(
                            "MENSAJE RECIBIDO",
                            "Tópico: " + topic + "\n\n" + message
                    );
                });
            }

            @Override
            public void onError(String error) {

                runOnUiThread(() -> {

                    if (!actividadActiva) return;

                    conectado = false;

                    actualizarEstado(
                            "ERROR DE CONEXIÓN MQTT",
                            false
                    );

                    btnConectarMQTT.setText("Conectar nuevamente");

                    btnEnviarMQTT.setEnabled(false);

                    Toast.makeText(
                            MqttActivity.this,
                            "Error MQTT: " + error,
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        });

        actualizarEstado(
                "CONECTANDO AL BROKER...",
                false
        );

        btnConectarMQTT.setEnabled(false);

        mqttManager.conectar();
    }

    // Conectar nuevamente
    private void conectarMQTT() {

        if (mqttManager == null) {
            iniciarMQTT();
            return;
        }

        conectado = false;

        btnConectarMQTT.setEnabled(false);
        btnEnviarMQTT.setEnabled(false);

        actualizarEstado(
                "INTENTANDO CONECTAR...",
                false
        );

        mqttManager.conectar();
    }

    // Enviar mensaje manual
    private void enviarMensaje() {

        String mensaje = etMensajeMQTT.getText()
                .toString()
                .trim();

        if (mensaje.isEmpty()) {

            etMensajeMQTT.setError(
                    "Escribe un mensaje"
            );

            return;
        }

        if (mqttManager == null || !mqttManager.estaConectado()) {

            Toast.makeText(
                    this,
                    "No existe conexión con el broker MQTT",
                    Toast.LENGTH_SHORT
            ).show();

            conectado = false;

            btnEnviarMQTT.setEnabled(false);

            actualizarEstado(
                    "SIN CONEXIÓN MQTT",
                    false
            );

            return;
        }

        mqttManager.publicar(mensaje);

        agregarMensaje(
                "MENSAJE ENVIADO",
                "Tópico: " + TOPIC + "\n\n" + mensaje
        );

        etMensajeMQTT.setText("");

        Toast.makeText(
                this,
                "Solicitud de publicación realizada",
                Toast.LENGTH_SHORT
        ).show();
    }

    // Agregar mensajes a la pantalla
    private void agregarMensaje(
            String titulo,
            String contenido) {

        tvMensajesVacios.setVisibility(View.GONE);

        TextView mensajeView = new TextView(this);

        String hora = new SimpleDateFormat(
                "HH:mm:ss",
                Locale.getDefault()
        ).format(new Date());

        mensajeView.setText(
                titulo
                        + " - "
                        + hora
                        + "\n\n"
                        + contenido
        );

        mensajeView.setTextSize(14);
        mensajeView.setTextColor(Color.BLACK);
        mensajeView.setPadding(24, 20, 24, 20);
        mensajeView.setBackgroundColor(
                Color.rgb(240, 243, 248)
        );

        LinearLayout.LayoutParams parametros =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        parametros.setMargins(0, 0, 0, 16);

        mensajeView.setLayoutParams(parametros);

        contenedorMensajes.addView(mensajeView, 0);
    }

    // Actualizar estado de conexión
    private void actualizarEstado(
            String estado,
            boolean activo) {

        tvEstadoMQTT.setText(estado);

        if (activo) {
            tvEstadoMQTT.setTextColor(
                    Color.rgb(22, 163, 74)
            );
        } else {
            tvEstadoMQTT.setTextColor(
                    Color.rgb(220, 38, 38)
            );
        }

        btnConectarMQTT.setEnabled(true);
    }

    // Cerrar conexión al salir
    @Override
    protected void onDestroy() {

        actividadActiva = false;

        if (mqttManager != null) {
            mqttManager.desconectar();
        }

        super.onDestroy();
    }
}
