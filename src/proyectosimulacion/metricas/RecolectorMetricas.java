package proyectosimulacion.metricas;

import proyectosimulacion.modelo.AreaAtencion;
import proyectosimulacion.modelo.Cama;
import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.TipoArea;
import proyectosimulacion.nucleo.Reloj;

/**
 * Recolecta y acumula todas las métricas del simulador hospitalario
 * durante la ejecución de la simulación.
 *
 */
public class RecolectorMetricas {

    // ── Constantes ────────────────────────────────────────────────────────────

    private static final int MAX_SNAPSHOTS = 1000;
    private static final int MAX_PACIENTES = 50000;

    // ── Referencias al sistema ────────────────────────────────────────────────

    private final Reloj           reloj;
    private final AreaAtencion    urgencias;
    private final AreaAtencion    consultaExterna;
    private final AreaAtencion    hospitalizacion;

    // ── Métricas de Urgencias ─────────────────────────────────────────────────

    private int    llegadasUrgencias;
    private int    atendidosUrgencias;
    private int    abandonosUrgencias;
    private double sumaEsperaUrgencias;
    private double sumaEnSistemaUrgencias;
    private double sumaTamanioCola_U;
    private double tiempoUltimoCambio_U;
    private int    tamanioCola_U;

    // ── Métricas de Consulta Externa ──────────────────────────────────────────

    private int    llegadasConsulta;
    private int    atendidosConsulta;
    private int    abandonosConsulta;
    private int    citasPerdidas;
    private double sumaEsperaConsulta;
    private double sumaEnSistemaConsulta;
    private double sumaTamanioCola_C;
    private double tiempoUltimoCambio_C;
    private int    tamanioCola_C;

    // ── Métricas de Hospitalización ───────────────────────────────────────────

    private int    llegadasHospitalizacion;
    private int    altasHospitalizacion;
    private int    abandonosHospitalizacion;
    private double sumaEstanciaHospitalizacion;
    private double sumaTamanioCola_H;
    private double tiempoUltimoCambio_H;
    private int    tamanioCola_H;
    private int    totalAsignacionesCama;
    private int    totalLiberacionesCama;

    // ── Métricas globales ─────────────────────────────────────────────────────

    private int    totalPacientesCreados;
    private int    totalAltasGlobal;
    private int    totalAbandonosGlobal;
    private double tiempoSimulacion;

    // ── Evolución temporal (snapshots) ────────────────────────────────────────

    private double[] snapTiempos;
    private int[]    snapColaUrgencias;
    private int[]    snapColaConsulta;
    private int[]    snapColaHospitalizacion;
    private double[] snapOcupacionCamas;
    private int[]    snapPacientesEnSistema;
    private int      numSnapshots;

    // ── Datos por paciente ────────────────────────────────────────────────────

    private double[] tiemposEsperaUrgencias;   // espera individual en urgencias
    private double[] tiemposEsperaConsulta;    // espera individual en consulta
    private double[] tiemposEstanciaHosp;      // estancia en hospitalización
    private double[] tiemposEnSistema;         // tiempo total en sistema

    private int contadorEsperaUrgencias;
    private int contadorEsperaConsulta;
    private int contadorEstanciaHosp;
    private int contadorEnSistema;

    // ── Analizador estadístico ────────────────────────────────────────────────

    private final AnalizadorEstadistico analizador;

    // ── Constructor ───────────────────────────────────────────────────────────

    public RecolectorMetricas(Reloj reloj,
            AreaAtencion urgencias,
            AreaAtencion consultaExterna,
            AreaAtencion hospitalizacion) {

        this.reloj           = reloj;
        this.urgencias       = urgencias;
        this.consultaExterna = consultaExterna;
        this.hospitalizacion = hospitalizacion;
        this.analizador      = new AnalizadorEstadistico();

        inicializarArreglos();
        reiniciarContadores();
    }

    // ── Inicialización ────────────────────────────────────────────────────────

    private void inicializarArreglos() {
        snapTiempos             = new double[MAX_SNAPSHOTS];
        snapColaUrgencias       = new int[MAX_SNAPSHOTS];
        snapColaConsulta        = new int[MAX_SNAPSHOTS];
        snapColaHospitalizacion = new int[MAX_SNAPSHOTS];
        snapOcupacionCamas      = new double[MAX_SNAPSHOTS];
        snapPacientesEnSistema  = new int[MAX_SNAPSHOTS];

        tiemposEsperaUrgencias  = new double[MAX_PACIENTES];
        tiemposEsperaConsulta   = new double[MAX_PACIENTES];
        tiemposEstanciaHosp     = new double[MAX_PACIENTES];
        tiemposEnSistema        = new double[MAX_PACIENTES];
    }

    private void reiniciarContadores() {
        llegadasUrgencias        = 0; atendidosUrgencias       = 0;
        abandonosUrgencias       = 0; sumaEsperaUrgencias      = 0;
        sumaEnSistemaUrgencias   = 0; sumaTamanioCola_U        = 0;
        tiempoUltimoCambio_U     = 0; tamanioCola_U            = 0;

        llegadasConsulta         = 0; atendidosConsulta        = 0;
        abandonosConsulta        = 0; citasPerdidas            = 0;
        sumaEsperaConsulta       = 0; sumaEnSistemaConsulta    = 0;
        sumaTamanioCola_C        = 0; tiempoUltimoCambio_C     = 0;
        tamanioCola_C            = 0;

        llegadasHospitalizacion  = 0; altasHospitalizacion     = 0;
        abandonosHospitalizacion = 0; sumaEstanciaHospitalizacion = 0;
        sumaTamanioCola_H        = 0; tiempoUltimoCambio_H     = 0;
        tamanioCola_H            = 0; totalAsignacionesCama    = 0;
        totalLiberacionesCama    = 0;

        totalPacientesCreados    = 0; totalAltasGlobal         = 0;
        totalAbandonosGlobal     = 0; tiempoSimulacion         = 0;

        numSnapshots             = 0;
        contadorEsperaUrgencias  = 0;
        contadorEsperaConsulta   = 0;
        contadorEstanciaHosp     = 0;
        contadorEnSistema        = 0;
    }

    // ── Registro de eventos ───────────────────────────────────────────────────

    public void registrarLlegada(Paciente paciente, TipoArea area) {
        totalPacientesCreados++;
        switch (area) {
            case URGENCIAS:        llegadasUrgencias++;        break;
            case CONSULTA_EXTERNA: llegadasConsulta++;         break;
            case HOSPITALIZACION:  llegadasHospitalizacion++;  break;
        }
    }

    public void registrarAlta(Paciente paciente, TipoArea area,
            double tiempoActual) {
        totalAltasGlobal++;

        double espera    = Math.max(0, paciente.getTiempoEspera());
        double enSistema = paciente.getTiempoEnSistema();
        if (enSistema < 0) enSistema = 0;

        // Tiempo en sistema global
        if (contadorEnSistema < MAX_PACIENTES) {
            tiemposEnSistema[contadorEnSistema++] = enSistema;
        }

        switch (area) {
            case URGENCIAS:
                atendidosUrgencias++;
                sumaEsperaUrgencias    += espera;
                sumaEnSistemaUrgencias += enSistema;
                if (contadorEsperaUrgencias < MAX_PACIENTES) {
                    tiemposEsperaUrgencias[contadorEsperaUrgencias++] = espera;
                }
                actualizarColaTiempo(area, tiempoActual);
                tamanioCola_U = Math.max(0, tamanioCola_U - 1);
                break;

            case CONSULTA_EXTERNA:
                atendidosConsulta++;
                sumaEsperaConsulta    += espera;
                sumaEnSistemaConsulta += enSistema;
                if (contadorEsperaConsulta < MAX_PACIENTES) {
                    tiemposEsperaConsulta[contadorEsperaConsulta++] = espera;
                }
                actualizarColaTiempo(area, tiempoActual);
                tamanioCola_C = Math.max(0, tamanioCola_C - 1);
                break;

            case HOSPITALIZACION:
                altasHospitalizacion++;
                // enSistema ya mide desde ingreso a hosp gracias a Paciente.java
                sumaEstanciaHospitalizacion += enSistema;
                if (contadorEstanciaHosp < MAX_PACIENTES && enSistema > 0) {
                    tiemposEstanciaHosp[contadorEstanciaHosp++] = enSistema;
                }
                actualizarColaTiempo(area, tiempoActual);
                tamanioCola_H = Math.max(0, tamanioCola_H - 1);
                break;
        }
    }

    public void registrarFinConsulta(Paciente paciente, double tiempoActual) {}

    public void registrarAbandono(Paciente paciente) {
        totalAbandonosGlobal++;
        TipoArea area = paciente.getAreaActual();
        if (area == null) return;
        switch (area) {
            case URGENCIAS:        abandonosUrgencias++;       break;
            case CONSULTA_EXTERNA: abandonosConsulta++;        break;
            case HOSPITALIZACION:  abandonosHospitalizacion++; break;
        }
    }

    public void registrarCitaPerdida(Paciente paciente) {
        citasPerdidas++;
    }

    public void registrarAsignacionCama(Paciente paciente, Cama cama) {
        totalAsignacionesCama++;
    }

    public void registrarLiberacionCama(double tiempoActual) {
        totalLiberacionesCama++;
    }

    // ── Recolección periódica ─────────────────────────────────────────────────

    public void recolectarPeriodicamente(double tiempoActual) {
        if (numSnapshots >= MAX_SNAPSHOTS) return;

        int colaU     = urgencias.getTamanioCola();
        int colaC     = consultaExterna.getTamanioCola();
        int colaH     = hospitalizacion.getTamanioCola();
        int camasOcup = hospitalizacion.getCamasOcupadas();
        int totalCamas = hospitalizacion.getContadorCamas();

        double ocupCamas = totalCamas > 0
            ? (double)(totalCamas - hospitalizacion.getCamasLibres()) / totalCamas
            : 0.0;

        snapTiempos[numSnapshots]             = tiempoActual;
        snapColaUrgencias[numSnapshots]       = colaU;
        snapColaConsulta[numSnapshots]        = colaC;
        snapColaHospitalizacion[numSnapshots] = colaH;
        snapOcupacionCamas[numSnapshots]      = ocupCamas;
        snapPacientesEnSistema[numSnapshots]  = colaU + colaC + colaH + camasOcup;

        actualizarColaTiempo(TipoArea.URGENCIAS,       tiempoActual);
        actualizarColaTiempo(TipoArea.CONSULTA_EXTERNA, tiempoActual);
        actualizarColaTiempo(TipoArea.HOSPITALIZACION,  tiempoActual);
        tamanioCola_U = colaU;
        tamanioCola_C = colaC;
        tamanioCola_H = colaH;

        numSnapshots++;
    }

    public void finalizarSimulacion(double tiempoFinal) {
        this.tiempoSimulacion = tiempoFinal;
        recolectarPeriodicamente(tiempoFinal);
    }

    // ── Acumulador de cola ────────────────────────────────────────────────────

    private void actualizarColaTiempo(TipoArea area, double tiempoActual) {
        switch (area) {
            case URGENCIAS:
                sumaTamanioCola_U += tamanioCola_U
                    * (tiempoActual - tiempoUltimoCambio_U);
                tiempoUltimoCambio_U = tiempoActual;
                break;
            case CONSULTA_EXTERNA:
                sumaTamanioCola_C += tamanioCola_C
                    * (tiempoActual - tiempoUltimoCambio_C);
                tiempoUltimoCambio_C = tiempoActual;
                break;
            case HOSPITALIZACION:
                sumaTamanioCola_H += tamanioCola_H
                    * (tiempoActual - tiempoUltimoCambio_H);
                tiempoUltimoCambio_H = tiempoActual;
                break;
        }
    }

    // ── Métricas calculadas ───────────────────────────────────────────────────

    public double getEsperaPromedioUrgencias() {
        return atendidosUrgencias > 0
            ? sumaEsperaUrgencias / atendidosUrgencias : 0.0;
    }

    public double getEsperaPromedioConsulta() {
        return atendidosConsulta > 0
            ? sumaEsperaConsulta / atendidosConsulta : 0.0;
    }

    public double getEstanciaPromedioHospitalizacion() {
        return altasHospitalizacion > 0
            ? sumaEstanciaHospitalizacion / altasHospitalizacion : 0.0;
    }

    public double getTamanioPromedioColaUrgencias() {
        if (numSnapshots == 0) return 0.0;
        double suma = 0;
        for (int i = 0; i < numSnapshots; i++) suma += snapColaUrgencias[i];
        return suma / numSnapshots;
    }

    public double getTamanioPromedioColaConsulta() {
        if (numSnapshots == 0) return 0.0;
        double suma = 0;
        for (int i = 0; i < numSnapshots; i++) suma += snapColaConsulta[i];
        return suma / numSnapshots;
    }

    public double getPorcentajeCitasPerdidas() {
        return llegadasConsulta > 0
            ? (double) citasPerdidas / llegadasConsulta : 0.0;
    }

    public double getPorcentajeAbandono() {
        return totalPacientesCreados > 0
            ? (double) totalAbandonosGlobal / totalPacientesCreados : 0.0;
    }

    public double getOcupacionHospitalaria() {
        int total = hospitalizacion.getContadorCamas();
        if (total == 0) return 0.0;
        return (double)(total - hospitalizacion.getCamasLibres()) / total;
    }

    public double getProbSaturacionUrgencias() {
        return urgencias.getProbabilidadSaturacion();
    }

    // ── Construcción del reporte ──────────────────────────────────────────────

    public ReporteSimulacion construirReporte() {
        return new ReporteSimulacion(this);
    }

    // ── Getters de arreglos para análisis ────────────────────────────────────

    public double[] getTiemposEsperaObservados() {
        double[] d = new double[contadorEsperaUrgencias];
        for (int i = 0; i < contadorEsperaUrgencias; i++) d[i] = tiemposEsperaUrgencias[i];
        return d;
    }

    public double[] getTiemposEsperaConsultaObservados() {
        double[] d = new double[contadorEsperaConsulta];
        for (int i = 0; i < contadorEsperaConsulta; i++) d[i] = tiemposEsperaConsulta[i];
        return d;
    }

    public double[] getTiemposEstanciaObservados() {
        double[] d = new double[contadorEstanciaHosp];
        for (int i = 0; i < contadorEstanciaHosp; i++) d[i] = tiemposEstanciaHosp[i];
        return d;
    }

    public double[] getTiemposEnSistemaObservados() {
        double[] d = new double[contadorEnSistema];
        for (int i = 0; i < contadorEnSistema; i++) d[i] = tiemposEnSistema[i];
        return d;
    }

    // ── Reinicio ──────────────────────────────────────────────────────────────

    public void reiniciar() {
        reiniciarContadores();
        for (int i = 0; i < MAX_SNAPSHOTS; i++) {
            snapTiempos[i] = snapOcupacionCamas[i] = 0;
            snapColaUrgencias[i] = snapColaConsulta[i] = 0;
            snapColaHospitalizacion[i] = snapPacientesEnSistema[i] = 0;
        }
        for (int i = 0; i < MAX_PACIENTES; i++) {
            tiemposEsperaUrgencias[i] = 0;
            tiemposEsperaConsulta[i]  = 0;
            tiemposEstanciaHosp[i]    = 0;
            tiemposEnSistema[i]       = 0;
        }
    }

    // ── Getters simples ───────────────────────────────────────────────────────

    public int    getLlegadasUrgencias()            { return llegadasUrgencias; }
    public int    getAtendidosUrgencias()           { return atendidosUrgencias; }
    public int    getAbandonosUrgencias()           { return abandonosUrgencias; }
    public int    getLlegadasConsulta()             { return llegadasConsulta; }
    public int    getAtendidosConsulta()            { return atendidosConsulta; }
    public int    getCitasPerdidas()                { return citasPerdidas; }
    public int    getLlegadasHospitalizacion()      { return llegadasHospitalizacion; }
    public int    getAltasHospitalizacion()         { return altasHospitalizacion; }
    public int    getTotalPacientesCreados()        { return totalPacientesCreados; }
    public int    getTotalAltasGlobal()             { return totalAltasGlobal; }
    public int    getTotalAbandonosGlobal()         { return totalAbandonosGlobal; }
    public double getTiempoSimulacion()             { return tiempoSimulacion; }
    public int    getNumSnapshots()                 { return numSnapshots; }
    public AnalizadorEstadistico getAnalizador()    { return analizador; }

    public double[] getSnapTiempos()             { return snapTiempos; }
    public int[]    getSnapColaUrgencias()       { return snapColaUrgencias; }
    public int[]    getSnapColaConsulta()        { return snapColaConsulta; }
    public int[]    getSnapColaHospitalizacion() { return snapColaHospitalizacion; }
    public double[] getSnapOcupacionCamas()      { return snapOcupacionCamas; }
    public int[]    getSnapPacientesEnSistema()  { return snapPacientesEnSistema; }

    @Override
    public String toString() {
        return String.format(
            "RecolectorMetricas[pacientes=%d, altas=%d, abandonos=%d, snapshots=%d]",
            totalPacientesCreados, totalAltasGlobal,
            totalAbandonosGlobal, numSnapshots
        );
    }
}