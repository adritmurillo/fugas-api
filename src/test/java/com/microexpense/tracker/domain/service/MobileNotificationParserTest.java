package com.microexpense.tracker.domain.service;

import com.microexpense.tracker.domain.model.CurrencyCode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobileNotificationParserTest {

    private final MobileNotificationParser parser = new MobileNotificationParser();

    @Test
    void parsesYapeOutflowAndInflowNotifications() {
        var outflow = parser.parse("Yape!", "¡Yapeaste! S/ 14.50 a Tambo Miraflores").orElseThrow();
        assertFalse(outflow.isIncome());
        assertEquals(new BigDecimal("14.50"), outflow.amount());
        assertEquals(CurrencyCode.PEN, outflow.currency());
        assertEquals("Tambo Miraflores", outflow.merchantOrCounterparty());

        var inflow = parser.parse("Yape!", "¡Te yapearon! S/ 250.00 de Maria Lopez").orElseThrow();
        assertTrue(inflow.isIncome());
        assertEquals(new BigDecimal("250.00"), inflow.amount());
        assertEquals("Maria Lopez", inflow.merchantOrCounterparty());

        var inflowAlt = parser.parse("Yape!", "Carlos Diaz te envió un pago por S/ 45.00").orElseThrow();
        assertTrue(inflowAlt.isIncome());
        assertEquals(new BigDecimal("45.00"), inflowAlt.amount());
        assertEquals("Carlos Diaz", inflowAlt.merchantOrCounterparty());
    }

    @Test
    void parsesPlinAndPeruvianBankUsdNotifications() {
        var plinOut = parser.parse("Plin", "Plineaste S/ 32.00 a Polleria Pardos").orElseThrow();
        assertFalse(plinOut.isIncome());
        assertEquals(new BigDecimal("32.00"), plinOut.amount());
        assertEquals("Polleria Pardos", plinOut.merchantOrCounterparty());

        var plinIn = parser.parse("Interbank", "Recibiste un Plin de S/ 1,200.50 de Sofia Vega").orElseThrow();
        assertTrue(plinIn.isIncome());
        assertEquals(new BigDecimal("1200.50"), plinIn.amount());
        assertEquals("Sofia Vega", plinIn.merchantOrCounterparty());

        var bankUsd = parser.parse("BCP", "Realizaste una compra por USD 12.99 en OPENAI *CHATGPT").orElseThrow();
        assertFalse(bankUsd.isIncome());
        assertEquals(new BigDecimal("12.99"), bankUsd.amount());
        assertEquals(CurrencyCode.USD, bankUsd.currency());
        assertTrue(bankUsd.merchantOrCounterparty().contains("OPENAI"));
    }

    @Test
    void ignoresPromotionsSweepstakesAndOtpSecurityAlerts() {
        assertEquals(Optional.empty(), parser.parse("Yape", "¡Gana S/ 500 participando en el sorteo Yape!"));
        assertEquals(Optional.empty(), parser.parse("BCP", "Tu clave dinámica es 482910. No la compartas."));
        assertEquals(Optional.empty(), parser.parse("Interbank", "Aprovecha 50% dscto en Tambo pagando con Plin"));
        assertEquals(Optional.empty(), parser.parse("", ""));
    }
}
