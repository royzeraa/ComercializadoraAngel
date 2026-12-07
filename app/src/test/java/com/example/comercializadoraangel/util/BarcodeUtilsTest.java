package com.example.comercializadoraangel.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Pruebas de UNIDAD: dígito verificador EAN-13 (CU-07). */
public class BarcodeUtilsTest {

    @Test
    public void digitoVerificador_ejemplosPublicosDeEan13() {
        assertEquals(7, BarcodeUtils.digitoVerificador("590123412345")); // 5901234123457
        assertEquals(1, BarcodeUtils.digitoVerificador("400638133393")); // 4006381333931
    }

    @Test
    public void digitoVerificador_codigosDeLosProductosDeEjemplo() {
        assertEquals(3, BarcodeUtils.digitoVerificador("780123450001")); // Nueces mariposa
        assertEquals(0, BarcodeUtils.digitoVerificador("780123450002")); // Almendras
        assertEquals(7, BarcodeUtils.digitoVerificador("780123450003")); // Pasas rubias
        assertEquals(4, BarcodeUtils.digitoVerificador("780123450004")); // Queso gauda
        assertEquals(1, BarcodeUtils.digitoVerificador("780123450005")); // Queso mantecoso
    }

    @Test
    public void digitoVerificador_siempreEntre0y9() {
        for (int i = 0; i < 200; i++) {
            String base = String.format("2%011d", i * 7919L);
            int d = BarcodeUtils.digitoVerificador(base);
            assertEquals(true, d >= 0 && d <= 9);
        }
    }
}
