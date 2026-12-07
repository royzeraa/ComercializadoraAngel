package com.example.comercializadoraangel.util;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.comercializadoraangel.HistorialActivity;
import com.example.comercializadoraangel.MovimientoActivity;
import com.example.comercializadoraangel.data.Movimiento;
import com.example.comercializadoraangel.data.ProductoItem;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Ficha del producto (CU-07 paso 46 y 47): SKU, nombre, categoría, stock actual, stock mínimo y
 * ubicación física, con acceso a Registrar entrada / salida según los permisos del usuario.
 * La usan el catálogo (al tocar una tarjeta) y el resultado del escáner de código de barras.
 */
public final class ProductoDetalleDialog {

    private ProductoDetalleDialog() {
    }

    public static void mostrar(Activity activity, ProductoItem p, boolean puedeMover) {
        String barras = p.codigoBarras == null || p.codigoBarras.isEmpty() ? "—" : p.codigoBarras;
        String ubicacion = p.ubicacionFisica == null || p.ubicacionFisica.isEmpty() ? "No registrada" : p.ubicacionFisica;
        String mensaje = "SKU: " + p.skuCodigo
                + "\nCódigo de barras: " + barras
                + "\nCategoría: " + p.nombreCategoria
                + "\nStock actual: " + p.stockActual + " " + p.unidadMedida
                + "\nStock mínimo: " + p.stockMinimo + " " + p.unidadMedida
                + "\nEstado: " + p.estadoStock()
                + "\nUbicación física: " + ubicacion;
        if (p.descripcion != null && !p.descripcion.isEmpty()) {
            mensaje += "\n\n" + p.descripcion;
        }

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(activity)
                .setTitle(p.nombre)
                .setView(crearContenido(activity, mensaje, p.codigoBarras))
                .setNegativeButton("Cerrar", null);

        if (puedeMover) {
            b.setPositiveButton("Registrar entrada", (d, w) -> abrirMovimiento(activity, p, Movimiento.ENTRADA));
            b.setNeutralButton("Registrar salida", (d, w) -> abrirMovimiento(activity, p, Movimiento.SALIDA));
        } else {
            b.setPositiveButton("Ver historial", (d, w) -> {
                Intent i = new Intent(activity, HistorialActivity.class);
                i.putExtra(HistorialActivity.EXTRA_ID_PRODUCTO, p.idProducto);
                activity.startActivity(i);
            });
        }
        b.show();
    }

    /** Texto de la ficha y, si el producto tiene código de barras, su imagen para escanear o imprimir. */
    private static View crearContenido(Activity activity, String mensaje, String codigoBarras) {
        float d = activity.getResources().getDisplayMetrics().density;
        int margen = (int) (24 * d);

        LinearLayout contenedor = new LinearLayout(activity);
        contenedor.setOrientation(LinearLayout.VERTICAL);
        contenedor.setPadding(margen, (int) (8 * d), margen, 0);

        TextView texto = new TextView(activity);
        texto.setText(mensaje);
        texto.setTextSize(15);
        contenedor.addView(texto);

        Bitmap imagen = BarcodeUtils.generar(codigoBarras, 800, 300);
        if (imagen != null) {
            ImageView iv = new ImageView(activity);
            iv.setImageBitmap(imagen);
            iv.setBackgroundColor(0xFFFFFFFF);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setPadding((int) (12 * d), (int) (12 * d), (int) (12 * d), (int) (12 * d));
            iv.setContentDescription("Código de barras del producto");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) (16 * d);
            contenedor.addView(iv, lp);
        }

        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        scroll.addView(contenedor);
        return scroll;
    }

    private static void abrirMovimiento(Activity activity, ProductoItem p, String tipo) {
        Intent i = new Intent(activity, MovimientoActivity.class);
        i.putExtra(MovimientoActivity.EXTRA_TIPO, tipo);
        i.putExtra(MovimientoActivity.EXTRA_ID_PRODUCTO, p.idProducto);
        activity.startActivity(i);
    }
}
