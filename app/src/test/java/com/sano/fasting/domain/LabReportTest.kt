package com.sano.fasting.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** All reports here are made up. */
class LabReportTest {
    private fun read(vararg lines: String) = LabReport.read(listOf(lines.map { l -> ReportLine(l.split('|').map { it.trim() }.filter { it.isNotEmpty() }) }), LocalDate.of(2026, 6, 1))
    private fun ReadReport.of(key: String) = results.single { it.marker == key }

    @Test
    fun readsATableWithUnitsAndRanges() {
        val r = read(
            "Test Name | Result | Unit | Bio. Ref. Interval | Method",
            "Hemoglobin | 13.2 | g/dL | 13.0-17.0 | Spectrophotometry",
            "Thyroid Stimulating Hormone - | 2.51 | µIU/mL | 0.35-4.94 | CMIA", "Ultrasensitive",
            "SGPT (Alanine Transaminase) | 31 | U/L | 0-45",
            "Cholesterol : HDL Cholesterol | 4.1 | Ratio | Desirable : 3.5-4.5",
            "Lipoprotein (a) | 12.5 | mg/dL | 0 - 30",
        )
        assertEquals(listOf("tsh", "hb", "alt", "chol_hdl", null).toSet(), r.results.map { it.marker }.toSet())
        assertEquals(13.2, r.of("hb").value, 0.0); assertEquals(13.0, r.of("hb").low!!, 0.0); assertNull(r.of("hb").doubt)
        assertEquals(2.51, r.of("tsh").value, 0.0)
        assertEquals("Lipoprotein (a)", r.results.single { it.marker == null }.name)
    }

    @Test
    fun ignoresEarlierResultsHeadingsAndAdvice() {
        val r = read(
            "Test Name | Result | Bio. Ref. Interval | Trends",
            "Lipid Profile | 02 Mar 26 | 18 Feb 23 | -", "211 | - | -", "Cholesterol - Total | 188 mg/dL | <= 199.9", "(10 - 199)",
            "Erythrocyte Sedimentation", "7 mm/hr | 0 - 10 | 12 | - | -", "Rate | (0.5 - 10)",
            "Calcium | 28 Dec 25 | 18 Feb 23",
            "HbA1c 5.7-6.4 At Risk For Diabetes", "Low HDL (males <40 mg/dl and females <50mg/dl).",
            "A value of 126 mg/dL or above means a person has diabetes", "Fasting not mandatory; TSH levels are subject to change 50%",
        )
        assertEquals(listOf("chol", "esr"), r.results.map { it.marker })
        assertEquals(7.0, r.of("esr").value, 0.0)
    }

    @Test
    fun convertsUnits() {
        val r = read(
            "T3, Total | 0.92 | ng/mL | 0.35-1.93", "Fasting Blood Sugar 5.6 mmol/L 3.9 - 5.5", "Platelet Count | 2.45 | lakhs/cumm | 1.5 - 4.5",
            "Total Leucocyte Count | 7,600 | cells/cu.mm | 4000 - 11000", "RBC Count 4.9 million/cumm 4.5-5.5", "Creatinine | 80 | µmol/L | 60 - 110", "Haemoglobin 142 g/L 130 - 170",
        )
        assertEquals(92.0, r.of("t3").value, 1e-6); assertEquals(193.0, r.of("t3").high!!, 1e-6); assertEquals("0.92 ng/mL", r.of("t3").printed)
        assertEquals(100.9, r.of("fbs").value, 0.01); assertEquals(245.0, r.of("platelets").value, 1e-6); assertEquals(7.6, r.of("wbc").value, 1e-6)
        assertEquals(4.9, r.of("rbc").value, 0.0); assertEquals(0.905, r.of("creatinine").value, 0.001); assertEquals(14.2, r.of("hb").value, 1e-6)
        assertTrue(r.results.all { it.doubt == null })
    }

    @Test
    fun asksWhenAResultCouldBeReadTwoWays() {
        val r = read(
            "Vitamin B12 | 310 | pg/mL | 200 - 900", "Vitamin B12 | 410 | pg/mL | 200 - 900",
            "Ferritin | 80", "Uric Acid | 5.1 | zz/L | 3 - 7", "CRP | < 0.5 | mg/L | 0 - 5", "Sodium | 138 | 141 | mmol/L | 136 - 145", "TSH | 250 | mIU/L | 0.4 - 4.0",
        )
        assertEquals(listOf(310.0, 410.0), r.of("vit_b12").options)
        assertEquals(Doubt.NO_UNIT, r.of("ferritin").doubt); assertEquals(Doubt.UNKNOWN_UNIT, r.of("uric_acid").doubt)
        assertEquals(Doubt.NOT_EXACT, r.of("crp").doubt); assertEquals("< 0.5 mg/L", r.of("crp").printed)
        assertEquals(listOf(138.0, 141.0), r.of("sodium").options); assertEquals(Doubt.UNUSUAL, r.of("tsh").doubt)
    }

    @Test
    fun aRangeCanStandInForAMissingUnit() {
        val r = read("25 OH Vitamin D 18.4 30 - 100", "Vitamin D (25-OH) | 18.4 | Deficiency:< 20,")
        assertNull(r.of("vit_d").doubt); assertEquals(18.4, r.of("vit_d").value, 0.0)
    }

    @Test
    fun urineResultsAreNotTakenForBloodResults() {
        val r = read("Sample Type : Urine", "Creatinine | 144.7 | mg/dL | 22-328", "Protein | Negative", "Sample Type : Serum", "Creatinine | 0.8 | mg/dL | 0.6-1.3")
        assertEquals(0.8, r.of("creatinine").value, 0.0)
    }

    @Test
    fun columnsInAnotherOrderAndFlags() {
        val r = read("TEST NAME | TECHNOLOGY | VALUE | UNITS", "TSH | C.L.I.A | 6.1 H | µIU/mL | 0.3 - 5.5", "Haemoglobin | g/dL | 13 - 17 | 12.1", "Triglycerides 210 H mg/dL <150", "Potassium 4.4mmol/L 3.5-5.1")
        assertEquals(6.1, r.of("tsh").value, 0.0); assertEquals(12.1, r.of("hb").value, 0.0)
        assertEquals(150.0, r.of("trig").high!!, 0.0); assertEquals(4.4, r.of("potassium").value, 0.0)
        assertTrue(r.results.all { it.doubt == null })
    }

    @Test
    fun findsWhoWhereAndWhen() {
        val r = read("Customer Name | : Mr.ALEX SAMPLE | Collected Via : X", "Collection Date | : 04/May/2026 08:56AM | Report Date : 05/May/2026", "This test has been performed at", "SAMPLE LABS CITY")
        assertEquals("Alex Sample", r.person); assertEquals("SAMPLE LABS CITY", r.lab)
        assertEquals(LocalDateTime.of(2026, 5, 4, 8, 56), r.taken); assertEquals(false, r.dateUnsure)
        assertTrue(read("Collected on 04/05/2026").dateUnsure)
        assertEquals(LocalDate.of(2026, 5, 4), read("Collected on 04/05/2026", "Printed 25/05/2026").taken!!.toLocalDate())
        assertNull(read("Hemoglobin 14 g/dL 13 - 17").taken)
    }
}
