package com.interconn.moto.work

import org.junit.Assert.assertEquals
import org.junit.Test

class AddressFinderTest {
    private fun check(expected: List<String>, vararg lines: String) =
        assertEquals(lines.joinToString(" | "), expected, AddressFinder.find(lines.toList()))

    private fun one(expected: String, vararg lines: String) = check(listOf(expected), *lines)

    @Test
    fun roadTypes() {
        one("Cra 15 # 93-60", "Cra 15 # 93-60")
        one("Calle 100 # 8-21", "Entregar en Calle 100 #8 - 21, Apto 301")
        one("CL. 45 # 13-08", "CL. 45#13-08")
        one("Kr 7 No. 72-41", "Kr 7 No. 72-41")
        one("Carrera 7 N° 72-41", "Carrera 7 N° 72-41")
        one("Avenida Carrera 68 # 13-20", "Avenida Carrera 68 # 13-20")
        one("Av. Calle 26 # 69-76", "Av. Calle 26 # 69–76")
        one("Ak 15 # 100-20", "Ak 15 # 100-20")
        one("Dg 40 # 22-10", "Dg 40 # 22-10")
        one("Transversal 5 # 3-40", "Transversal 5 # 3-40")
        one("Circular 4 # 70-15", "Circular 4 # 70-15")
    }

    @Test
    fun lettersBisAndSides() {
        one("Calle 45A Bis # 13B-08 Sur", "Calle 45A Bis # 13B-08 Sur")
        one("Cra 7 Bis B # 124 C-15", "Cra 7 Bis B # 124 C - 15")
        one("Calle 10 Sur # 50-12", "Calle 10 Sur # 50-12")
    }

    @Test
    fun withoutMarkOnlyOnOneLine() {
        one("Cra 15 93-60", "Cra 15 93-60")
        check(emptyList(), "Calle 26", "10-15 min")
    }

    @Test
    fun splitInTwoLines() {
        one("Carrera 15 # 93-60", "Carrera 15 #", "93-60")
        one("Carrera 15 # 93-60", "Carrera 15", "# 93-60 Bogotá")
    }

    @Test
    fun severalInOrderWithoutRepeats() {
        check(
            listOf("Cra 15 # 93-60", "Calle 72 # 10-34"),
            "Recoger", "Cra 15 # 93-60", "Entregar", "Calle 72 #10-34", "cra 15 #93-60",
        )
    }

    @Test
    fun ignoresPricesTimesPhonesAndOrders() {
        check(
            emptyList(),
            "$ 12.500", "10:30 - 10:45", "300 123-4567", "Pedido # 123-45", "15-20 min", "3,2 km",
            "Cl 300 123-4567", "Local 15 # 93-60",
        )
    }
}
