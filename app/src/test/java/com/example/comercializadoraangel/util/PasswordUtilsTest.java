package com.example.comercializadoraangel.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Pruebas de UNIDAD: PasswordUtils (RF-01, las contraseñas nunca se guardan en texto plano). */
public class PasswordUtilsTest {

    @Test
    public void hash_tiene64CaracteresHexadecimales() {
        String h = PasswordUtils.hash("cualquierClave");
        assertEquals(64, h.length());
        assertTrue(h.matches("[0-9a-f]{64}"));
    }

    @Test
    public void hash_esDeterministico() {
        assertEquals(PasswordUtils.hash("admin123"), PasswordUtils.hash("admin123"));
    }

    @Test
    public void hash_deAdmin123_coincideConSha256Conocido() {
        assertEquals("240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9",
                PasswordUtils.hash("admin123"));
    }

    @Test
    public void hash_clavesDistintasDanHashDistinto() {
        assertNotEquals(PasswordUtils.hash("admin123"), PasswordUtils.hash("admin124"));
    }

    @Test
    public void hash_noGuardaLaContrasenaEnTextoPlano() {
        assertNotEquals("admin123", PasswordUtils.hash("admin123"));
    }
}
