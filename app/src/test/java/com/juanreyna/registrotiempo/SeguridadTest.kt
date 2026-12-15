package com.juanreyna.registrotiempo

import com.juanreyna.registrotiempo.domain.model.CodigoEmpresa
import com.juanreyna.registrotiempo.util.Csv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeguridadTest {
    @Test fun `un nombre con formula queda como texto en Excel`() {
        assertEquals("'=1+1", Csv.celda("=1+1"))
        assertEquals("'+A1", Csv.celda("+A1"))
        assertEquals("'@SUM(A1)", Csv.celda("@SUM(A1)"))
        assertEquals("'  =1+1", Csv.celda("  =1+1"))
        assertEquals("'-2+3", Csv.celda("-2+3"))
        assertEquals("\"'=HYPERLINK(\"\"http://x\"\";\"\"a\"\")\"", Csv.celda("=HYPERLINK(\"http://x\";\"a\")"))
    }

    @Test fun `los datos normales no cambian`() {
        assertEquals("Ana Pérez;12345678;-12.50;0,75;;S/", Csv.fila("Ana Pérez", "12345678", "-12.50", "0,75", null, "S/"))
    }

    @Test fun `un nombre no puede abrir otra columna ni otra fila`() {
        assertEquals("\"Ana;9999\"", Csv.celda("Ana;9999"))
        assertEquals("\"Ana\n9999\"", Csv.celda("Ana\n9999"))
    }

    @Test fun `codigos nuevos validos y sin repetirse`() {
        val codigos = List(2_000) { CodigoEmpresa.generar() }
        assertTrue(codigos.all { CodigoEmpresa.esValido(it) && it.length == CodigoEmpresa.LARGO_MAXIMO })
        assertEquals(codigos.size, codigos.toSet().size)
    }

    @Test fun `el codigo antiguo sigue sirviendo`() {
        assertTrue(CodigoEmpresa.esValido("ADM-8392-X"))
        listOf("ADM-8392", "ADM-8392-XY", "ADM-839-X", "adm-8392-x", "ADM-8392-X/..").forEach { assertFalse(it, CodigoEmpresa.esValido(it)) }
    }
}
