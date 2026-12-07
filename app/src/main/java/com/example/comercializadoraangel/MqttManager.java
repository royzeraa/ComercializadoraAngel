
package com.example.comercializadoraangel;

import android.content.Context;
import android.util.Log;

import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;

import java.nio.charset.StandardCharsets;

public class MqttManager {

    private static final String TAG = "MQTT";
    private static final String BROKER =
            "tcp://test.mosquitto.org:1883";

    private static final String TOPIC =
            "comercializadoraangel/inventario";

    private MqttClient cliente;
    private final Context context;

    public interface MqttListener {
        void onConnected();
        void onMessageReceived(String topic, String message);
        void onError(String error);
    }

    private MqttListener listener;

    public MqttManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public void setListener(MqttListener listener) {
        this.listener = listener;
    }

    public void conectar() {
        new Thread(() -> {
            try {
                String clientId = "ComercializadoraAngel-"
                        + System.currentTimeMillis();

                cliente = new MqttClient(
                        BROKER,
                        clientId,
                        null
                );

                cliente.setCallback(new MqttCallback() {
                    @Override
                    public void connectionLost(Throwable cause) {
                        Log.e(TAG, "Conexión perdida",
                                cause);
                        if (listener != null) {
                            listener.onError(
                                    "Se perdió la conexión MQTT"
                            );
                        }
                    }

                    @Override
                    public void messageArrived(
                            String topic,
                            MqttMessage message) {

                        String contenido = new String(
                                message.getPayload(),
                                StandardCharsets.UTF_8
                        );

                        Log.d(TAG, "Mensaje recibido: "
                                + contenido);

                        if (listener != null) {
                            listener.onMessageReceived(
                                    topic,
                                    contenido
                            );
                        }
                    }

                    @Override
                    public void deliveryComplete(
                            IMqttDeliveryToken token) {
                        Log.d(TAG, "Mensaje entregado");
                    }
                });

                MqttConnectOptions opciones =
                        new MqttConnectOptions();

                opciones.setCleanSession(true);
                opciones.setConnectionTimeout(15);
                opciones.setKeepAliveInterval(30);
                opciones.setAutomaticReconnect(true);

                cliente.connect(opciones);

                cliente.subscribe(TOPIC, 1);

                Log.d(TAG, "Conectado y suscrito a " + TOPIC);

                if (listener != null) {
                    listener.onConnected();
                }

            } catch (MqttException e) {
                Log.e(TAG, "Error de conexión MQTT", e);

                if (listener != null) {
                    listener.onError(e.getMessage());
                }
            }
        }).start();
    }

    public void publicar(String mensaje) {
        new Thread(() -> {
            try {
                if (cliente == null || !cliente.isConnected()) {
                    Log.e(TAG, "MQTT no está conectado");
                    if (listener != null) {
                        listener.onError(
                                "No hay conexión MQTT"
                        );
                    }
                    return;
                }

                MqttMessage mqttMessage = new MqttMessage(
                        mensaje.getBytes(StandardCharsets.UTF_8)
                );

                mqttMessage.setQos(1);

                cliente.publish(TOPIC, mqttMessage);

                Log.d(TAG, "Publicado: " + mensaje);

            } catch (MqttException e) {
                Log.e(TAG, "Error al publicar", e);

                if (listener != null) {
                    listener.onError(e.getMessage());
                }
            }
        }).start();
    }

    public boolean estaConectado() {
        return cliente != null && cliente.isConnected();
    }

    public void desconectar() {
        new Thread(() -> {
            try {
                if (cliente != null && cliente.isConnected()) {
                    cliente.disconnect();
                    cliente.close();
                    Log.d(TAG, "MQTT desconectado");
                }
            } catch (MqttException e) {
                Log.e(TAG, "Error al desconectar", e);
            }
        }).start();
    }
}
