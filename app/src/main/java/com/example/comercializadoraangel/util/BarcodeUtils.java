package com.example.comercializadoraangel.util;

import android.graphics.Bitmap;

import com.example.comercializadoraangel.data.DBHelper;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.util.Random;

/**
 * Genera la imagen del código de barras de un producto (como en el supermercado), para poder
 * imprimirla o mostrarla en pantalla y escanearla con la cámara de la propia app.
 */
public final class BarcodeUtils {

    private static final Random AZAR = new Random();

    private BarcodeUtils() {
    }

    /**
     * Devuelve el código de barras como imagen. Usa EAN-13 cuando el texto son 13 dígitos con
     * dígito verificador correcto; en cualquier otro caso usa Code 128 (acepta letras y números).
     * En ambos casos, al escanear la imagen se obtiene exactamente el mismo número escrito.
     * Devuelve null si el texto está vacío o no se puede codificar.
     */
    public static Bitmap generar(String codigo, int ancho, int alto) {
        if (codigo == null || codigo.trim().isEmpty()) {
            return null;
        }
        String texto = codigo.trim();
        BarcodeEncoder encoder = new BarcodeEncoder();
        if (texto.matches("\\d{13}")) {
            try {
                return encoder.encodeBitmap(texto, BarcodeFormat.EAN_13, ancho, alto);
            } catch (Exception e) {
                // Dígito verificador inválido: se cae a Code 128
            }
        }
        try {
            return encoder.encodeBitmap(texto, BarcodeFormat.CODE_128, ancho, alto);
        } catch (Exception e) {
            return null;
        }
    }

    /** Dígito verificador EAN-13 para los 12 primeros dígitos. */
    public static int digitoVerificador(String doceDigitos) {
        int suma = 0;
        for (int i = 0; i < 12; i++) {
            int d = doceDigitos.charAt(i) - '0';
            suma += (i % 2 == 0) ? d : d * 3;
        }
        return (10 - (suma % 10)) % 10;
    }

    /**
     * Crea un EAN-13 de uso interno (los que empiezan con 2 están reservados para uso de la
     * propia tienda) que todavía no esté asociado a otro producto.
     */
    public static String generarEan13Interno(DBHelper db, int idProductoExcluido) {
        for (int intento = 0; intento < 50; intento++) {
            StringBuilder sb = new StringBuilder("2");
            for (int i = 0; i < 11; i++) {
                sb.append(AZAR.nextInt(10));
            }
            String codigo = sb.toString() + digitoVerificador(sb.toString());
            if (db.contarProductosPorBarras(codigo, idProductoExcluido) == 0) {
                return codigo;
            }
        }
        return null;
    }
}
