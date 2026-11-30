package com.duoc.lims.limsbackend.service;

import com.duoc.lims.limsbackend.dto.AnomaliaDTO;
import com.duoc.lims.limsbackend.model.AnalisisCatalogo;
import com.duoc.lims.limsbackend.model.Muestra;
import com.duoc.lims.limsbackend.model.MuestraAnalisis;
import com.duoc.lims.limsbackend.model.Resultado;
import com.duoc.lims.limsbackend.model.SitioMuestreo;
import com.duoc.lims.limsbackend.model.enums.TipoMuestra;
import com.duoc.lims.limsbackend.repository.ResultadoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * PR-20 — Pruebas unitarias de la detección de valores atípicos (AnomaliaService).
 *
 * No usan la base de datos: el historial de resultados se simula con Mockito,
 * así que se pueden ejecutar con Docker apagado:
 *     .\mvnw.cmd test -Dtest=AnomaliaServiceTest
 */
class AnomaliaServiceTest {

    private static final int ID_SALINIDAD = 10;

    private ResultadoRepository resultadoRepository;
    private AnomaliaService anomaliaService;

    private AnalisisCatalogo salinidad;
    private SitioMuestreo bahiaIlque;
    private int siguienteIdMuestra = 1;

    @BeforeEach
    void preparar() {
        resultadoRepository = mock(ResultadoRepository.class);
        anomaliaService = new AnomaliaService(resultadoRepository);

        salinidad = new AnalisisCatalogo();
        salinidad.setId(ID_SALINIDAD);
        salinidad.setNombre("Salinidad");
        salinidad.setUnidadMedida("PSU");

        bahiaIlque = new SitioMuestreo();
        bahiaIlque.setId(1);
        bahiaIlque.setCodigo("ST-001");
        bahiaIlque.setNombre("Bahía Ilque, estación 3");
    }

    @Test
    @DisplayName("Un valor habitual para el sitio no se marca como atípico")
    void valorNormalNoEsAtipico() {
        historialDeSalinidad(31.2, 31.3, 31.4, 31.5, 31.6, 31.7, 31.8);   // mediana 31,5

        AnomaliaDTO r = anomaliaService.evaluar(analisisNuevo(), new BigDecimal("31.6"), null);

        assertTrue(r.isEvaluado(), "Con 7 resultados previos el sistema debe evaluar");
        assertFalse(r.isAnomalo(), "31,6 está cerca de la mediana: no es atípico");
        assertEquals(7, r.getTamanoHistorial());
    }

    @Test
    @DisplayName("27 PSU está dentro del rango, pero es atípico para un sitio que ronda 31,5")
    void valorRaroParaElSitioEsAtipico() {
        historialDeSalinidad(31.2, 31.3, 31.4, 31.5, 31.6, 31.7, 31.8);

        AnomaliaDTO r = anomaliaService.evaluar(analisisNuevo(), new BigDecimal("27"), null);

        assertTrue(r.isEvaluado());
        assertTrue(r.isAnomalo(), "27 se aleja demasiado de la mediana del sitio: debe ser atípico");
        assertTrue(r.getPuntaje().compareTo(AnomaliaService.UMBRAL.negate()) < 0,
                "El puntaje debe ser menor que -3,5 (valor bajo la mediana)");
    }

    @Test
    @DisplayName("Con menos de 5 resultados previos no evalúa y avisa que falta historial")
    void sinHistorialSuficienteNoEvalua() {
        historialDeSalinidad(31.4, 31.5, 31.6);

        AnomaliaDTO r = anomaliaService.evaluar(analisisNuevo(), new BigDecimal("27"), null);

        assertFalse(r.isEvaluado(), "Con 3 resultados no hay base para comparar");
        assertFalse(r.isAnomalo(), "Si no evalúa, no puede marcar el valor como atípico");
        assertTrue(r.getMensaje().contains("Sin historial suficiente"));
    }

    // ---------------------------------------------------------------- datos de prueba

    /** Simula resultados previos de salinidad en Bahía Ilque, cada uno de una muestra distinta. */
    private void historialDeSalinidad(double... valores) {
        List<Resultado> historial = new ArrayList<>();
        for (double v : valores) {
            Resultado r = new Resultado();
            r.setId(siguienteIdMuestra);
            r.setValorResultado(BigDecimal.valueOf(v));
            r.setMuestraAnalisis(muestraAnalisis(nuevaMuestra()));
            historial.add(r);
        }
        when(resultadoRepository.findByMuestraAnalisis_Analisis_Id(ID_SALINIDAD)).thenReturn(historial);
    }

    /** El análisis de salinidad de la muestra nueva que se está evaluando. */
    private MuestraAnalisis analisisNuevo() {
        return muestraAnalisis(nuevaMuestra());
    }

    private Muestra nuevaMuestra() {
        Muestra m = new Muestra();
        m.setId(siguienteIdMuestra++);
        m.setSitio(bahiaIlque);
        m.setTipoMuestra(TipoMuestra.AGUA_DE_MAR);
        return m;
    }

    private MuestraAnalisis muestraAnalisis(Muestra muestra) {
        MuestraAnalisis ma = new MuestraAnalisis();
        ma.setMuestra(muestra);
        ma.setAnalisis(salinidad);
        return ma;
    }
}
