package com.example.comercializadoraangel.util;

import android.Manifest;
import android.content.pm.PackageManager;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.ArrayList;
import java.util.List;

/**
 * RF-20 / CU-07: lector de códigos de barras con la cámara (librería ZXing).
 * Pide el permiso de cámara si hace falta. Debe crearse en onCreate() de la Activity
 * (antes de que la pantalla esté visible), porque registra los "launchers" de resultados.
 */
public class EscanerCodigo {

    public interface Listener {
        /** Se leyó un código (ya sin espacios). */
        void onCodigoLeido(String codigo);

        /** El usuario no autorizó la cámara: la pantalla debe ofrecer búsqueda manual. */
        void onPermisoDenegado();
    }

    /** Formato del último código leído (EAN_13, UPC_A, CODE_128...), útil para diagnosticar lecturas. */
    private static String ultimoFormato = "";

    public static String getUltimoFormato() {
        return ultimoFormato;
    }

    private final ComponentActivity activity;
    private final ActivityResultLauncher<String> permisoCamara;
    private final ActivityResultLauncher<ScanOptions> lector;

    public EscanerCodigo(ComponentActivity activity, Listener listener) {
        this.activity = activity;

        this.lector = activity.registerForActivityResult(new ScanContract(), resultado -> {
            // contents == null cuando el usuario cancela (botón Atrás) sin haber leído nada
            if (resultado != null && resultado.getContents() != null) {
                ultimoFormato = resultado.getFormatName() == null ? "" : resultado.getFormatName();
                listener.onCodigoLeido(resultado.getContents().trim());
            }
        });

        this.permisoCamara = activity.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), concedido -> {
                    if (concedido) {
                        abrirLector();
                    } else {
                        listener.onPermisoDenegado();
                    }
                });
    }

    /** Solicita el permiso (si falta) y abre la cámara. */
    public void escanear() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            abrirLector();
        } else {
            permisoCamara.launch(Manifest.permission.CAMERA);
        }
    }

    private void abrirLector() {
        ScanOptions opciones = new ScanOptions();
        // Solo los formatos que usa la app: EAN-13 / UPC-A (productos) y Code 128 (códigos manuales).
        // Se descartan EAN-8, UPC-E, Code 39 y QR: son cortos y dan lecturas falsas al enfocar
        // solo una parte de un EAN-13 (el lector "inventa" un código de 8 dígitos).
        List<String> formatos = new ArrayList<>();
        formatos.add(ScanOptions.EAN_13);
        formatos.add(ScanOptions.UPC_A);
        formatos.add(ScanOptions.CODE_128);
        opciones.setDesiredBarcodeFormats(formatos);
        opciones.setPrompt("Enfoca el código de barras dentro del recuadro");
        opciones.setBeepEnabled(true);
        opciones.setOrientationLocked(false);
        lector.launch(opciones);
    }
}
