package com.vendofacil.app.core

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MoneyAndRulesTest {
    @Test fun formatea_con_miles_y_centavos() {
        assertEquals("$0.00", Money.format(0))
        assertEquals("$25.00", Money.format(2500))
        assertEquals("$1,234.50", Money.format(123450))
        assertEquals("$99,999.99", Money.format(Money.MAX_CENTS))
        assertEquals("-$5.05", Money.format(-505))
        assertEquals("$1,000,000.00", Money.format(100_000_000))
    }

    @Test fun interpreta_lo_que_escribe_el_usuario() {
        assertEquals(2500L, Money.parse("25"))
        assertEquals(2550L, Money.parse("25.5"))
        assertEquals(2550L, Money.parse("25.50"))
        assertEquals(2500L, Money.parse("25."))
        assertEquals(123450L, Money.parse("$1,234.50"))
        assertEquals(2550L, Money.parse("25,50"), "coma decimal de algunos teclados")
        assertEquals(123400L, Money.parse("1,234"), "coma de miles")
        assertNull(Money.parse("")); assertNull(Money.parse("abc")); assertNull(Money.parse("1.234"))
        assertNull(Money.parse("-5")); assertNull(Money.parse("12345678"))
    }

    @Test fun ida_y_vuelta_para_edicion() {
        for (c in listOf(1L, 99L, 100L, 2550L, 2500L, Money.MAX_CENTS)) assertEquals(c, Money.parse(Money.toInput(c)))
        assertEquals("", Money.toInput(null))
    }

    @Test fun reglas_de_nombre() {
        assertEquals(Field.Ok("Elote"), ProductRules.name("  Elote  "))
        assertEquals(Field.Error(Reason.EMPTY), ProductRules.name("   "))
        assertEquals(Field.Ok("x".repeat(40)), ProductRules.name("x".repeat(40)))
        assertEquals(Field.Error(Reason.TOO_LONG), ProductRules.name("x".repeat(41)))
        assertEquals(Field.Ok("🌽".repeat(40)), ProductRules.name("🌽".repeat(40)), "cuenta caracteres, no unidades UTF-16")
    }

    @Test fun reglas_de_precio_y_costo() {
        assertEquals(Field.Ok(2500L), ProductRules.price("25"))
        assertEquals(Field.Error(Reason.EMPTY), ProductRules.price(""))
        assertEquals(Field.Error(Reason.ZERO), ProductRules.price("0"))
        assertEquals(Field.Error(Reason.INVALID), ProductRules.price("veinte"))
        assertEquals(Field.Ok(Money.MAX_CENTS), ProductRules.price("99999.99"))
        assertEquals(Field.Error(Reason.TOO_HIGH), ProductRules.price("100000"))
        assertEquals(Field.Ok(null), ProductRules.cost("  "))
        assertEquals(Field.Ok(0L), ProductRules.cost("0"), "costo cero es válido")
        assertEquals(Field.Error(Reason.INVALID), ProductRules.cost("x"))
        assertEquals(Field.Ok(null), ProductRules.description("   "))
        assertEquals(Field.Error(Reason.TOO_LONG), ProductRules.description("d".repeat(141)))
    }

    @Test fun csv_escapa_y_protege_de_formulas() {
        assertEquals("a,\"b,c\",\"d\"\"e\"\r\n", Csv.row("a", "b,c", "d\"e"))
        assertEquals("'=SUMA(A1)", Csv.escape("=SUMA(A1)"))
        assertEquals("", Csv.escape(null))
        assertEquals("25.50", Csv.amount(2550)); assertEquals("25.00", Csv.amount(2500)); assertEquals("", Csv.amount(null))
        assertTrue(Csv.BOM.isNotEmpty())
    }
}
