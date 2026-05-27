package proyectosimulacion.nucleo;

import proyectosimulacion.modelo.AreaAtencion;
import proyectosimulacion.modelo.Cama;
import proyectosimulacion.modelo.EstadoPaciente;
import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.Recurso;
import proyectosimulacion.modelo.TipoArea;
import proyectosimulacion.modelo.TipoEvento;
import proyectosimulacion.estocastico.FabricaDistribuciones;
import proyectosimulacion.markov.CadenaMarkov;
import proyectosimulacion.colas.GestorColas;
import proyectosimulacion.metricas.RecolectorMetricas;
import proyectosimulacion.configuracion.ConfiguracionSimulacion;

/**
 * Motor principal del simulador de eventos discretos (DES).
 *
 * Orquesta la ejecución completa de la simulación hospitalaria:
 *   1. Inicializa todos los componentes del sistema
 *   2. Programa los eventos iniciales
 *   3. Ejecuta el bucle principal DES
 *   4. Despacha cada evento al manejador correspondiente
 *   5. Genera eventos futuros como consecuencia
 *   6. Recolecta métricas periódicamente
 *   7. Finaliza y entrega resultados
 *
 * Bucle principal DES:
 *   mientras ColaPrioridad no esté vacía Y simulación no terminada:
 *       evento = colaPrioridad.desencolar()
 *       reloj.avanzarA(evento.getTiempo())
 *       procesarEvento(evento)
 */
public class MotorSimulacion {

    // ── Componentes principales ───────────────────────────────────────────────

    private ColaPrioridad colaPrioridad;
    private Reloj reloj;
    private ConfiguracionSimulacion configuracion;
    private FabricaDistribuciones fabrica;
    private CadenaMarkov cadenaMarkov;
    private GestorColas gestorColas;
    private RecolectorMetricas recolectorMetricas;

    // ── Áreas del hospital ────────────────────────────────────────────────────

    private AreaAtencion urgencias;
    private AreaAtencion consultaExterna;
    private AreaAtencion hospitalizacion;

    // ── Control del motor ─────────────────────────────────────────────────────

    private int contadorPacientes;
    private boolean inicializado;
    private boolean enEjecucion;
    private int numeroCorrida;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param configuracion Configuración completa de la simulación
     */
    public MotorSimulacion(ConfiguracionSimulacion configuracion) {
        if (configuracion == null) {
            throw new IllegalArgumentException(
                "La configuración no puede ser nula."
            );
        }
        this.configuracion     = configuracion;
        this.contadorPacientes = 0;
        this.inicializado      = false;
        this.enEjecucion       = false;
        this.numeroCorrida     = 0;
    }

    // ── Inicialización ────────────────────────────────────────────────────────

    /**
     * Inicializa todos los componentes del simulador.
     * Debe llamarse antes de ejecutar la simulación.
     *
     * Pasos:
     *   1. Crear el reloj con la duración configurada
     *   2. Crear la cola de prioridad
     *   3. Inicializar la fábrica de distribuciones
     *   4. Crear las áreas con sus recursos y camas
     *   5. Inicializar la cadena de Markov
     *   6. Inicializar el gestor de colas
     *   7. Inicializar el recolector de métricas
     *   8. Programar eventos iniciales
     */
    public void inicializar() {

        // 1. Reloj
        reloj = new Reloj(
            configuracion.getDuracionSimulacion(),
            configuracion.getPeriodoRecoleccion()
        );

        // 2. Cola de prioridad
        colaPrioridad = new ColaPrioridad();

        // 3. Fábrica de distribuciones
        fabrica = new FabricaDistribuciones(configuracion.getSemilla());
        fabrica.crearParaUrgencias(
            configuracion.getLambdaLlegadasUrgencias(),
            configuracion.getMediaTriageUrgencias(),
            configuracion.getMediaConsultaUrgencias(),
            configuracion.getMediaObservacionUrgencias()
        );
        fabrica.crearParaConsultaExterna(
            configuracion.getSigmaPerturbacionCitas(),
            configuracion.getMediaConsultaExterna()
        );
        fabrica.crearParaHospitalizacion(
            configuracion.getMediaEstanciaHospitalizacion(),
            configuracion.getMediaLiberacionCama(),
            configuracion.getMediaAtencionHospitalizacion()
        );

        // 4. Crear áreas
        urgencias = new AreaAtencion(
            TipoArea.URGENCIAS, "Urgencias",
            configuracion.getCapacidadSalaEsperaUrgencias()
        );
        consultaExterna = new AreaAtencion(
            TipoArea.CONSULTA_EXTERNA, "Consulta Externa",
            configuracion.getCapacidadSalaEsperaConsulta()
        );
        hospitalizacion = new AreaAtencion(
            TipoArea.HOSPITALIZACION, "Hospitalización",
            configuracion.getCapacidadSalaEsperaHospitalizacion()
        );

        // Recursos de urgencias
        for (int i = 0; i < configuracion.getMedicosUrgencias(); i++) {
            urgencias.agregarRecurso(new Recurso(
                i, Recurso.TipoRecurso.MEDICO, TipoArea.URGENCIAS,
                configuracion.getCapacidadPorMedicoUrgencias()
            ));
        }

        // Recursos de consulta externa
        for (int i = 0; i < configuracion.getMedicosConsultaExterna(); i++) {
            consultaExterna.agregarRecurso(new Recurso(
                i, Recurso.TipoRecurso.MEDICO, TipoArea.CONSULTA_EXTERNA,
                configuracion.getCapacidadPorMedicoConsulta()
            ));
        }

        // Camas y médicos de hospitalización
        for (int i = 0; i < configuracion.getTotalCamas(); i++) {
            hospitalizacion.agregarCama(
                new Cama(i, "Sala-" + (i / 4 + 1))
            );
        }
        for (int i = 0; i < configuracion.getMedicosHospitalizacion(); i++) {
            hospitalizacion.agregarRecurso(new Recurso(
                i, Recurso.TipoRecurso.MEDICO, TipoArea.HOSPITALIZACION,
                configuracion.getCapacidadPorMedicoHospitalizacion()
            ));
        }

        // 5. Cadena de Markov
        cadenaMarkov = new CadenaMarkov(fabrica.getGeneradorBase());
        cadenaMarkov.inicializarFlujosEstandar(
            configuracion.getProbTransicionUrgenciasHospitalizacion(),
            configuracion.getProbTransicionUrgenciasObservacion()
        );

        // 6. Gestor de colas
        gestorColas = new GestorColas(
            urgencias, consultaExterna, hospitalizacion
        );

        // 7. Recolector de métricas
        recolectorMetricas = new RecolectorMetricas(
            reloj, urgencias, consultaExterna, hospitalizacion
        );

        // 8. Eventos iniciales
        programarEventosIniciales();
        inicializado = true;
    }

    /**
     * Programa los eventos con los que arranca la simulación.
     */
    private void programarEventosIniciales() {

        // Primera llegada a urgencias
        double tiempoPrimeraLlegada = fabrica
            .getExponencial("urgencias.llegadas")
            .tiempoHastaProximoEvento();
        colaPrioridad.encolar(
            Evento.llegadaUrgencias(tiempoPrimeraLlegada, null)
        );

        // Primeras citas de consulta externa
        programarCitasDia(0.0);

        // Fin de simulación
        colaPrioridad.encolar(
            Evento.finSimulacion(configuracion.getDuracionSimulacion())
        );

        // Primera recolección de métricas
        colaPrioridad.encolar(
            Evento.recoleccionMetricas(configuracion.getPeriodoRecoleccion())
        );
    }

    /**
     * Programa las citas de consulta externa para un día.
     *
     * @param tiempoBase Inicio del día en minutos simulados
     */
    private void programarCitasDia(double tiempoBase) {
        double intervaloCitas = configuracion.getIntervaloCitasMinutos();
        int citasPorDia       = configuracion.getCitasPorDia();
        double horaInicio     = tiempoBase
            + configuracion.getHoraInicioCitasMinutos();

        for (int i = 0; i < citasPorDia; i++) {
            double horaProgramada = horaInicio + i * intervaloCitas;
            if (horaProgramada >= configuracion.getDuracionSimulacion()) break;

            double perturbacion = fabrica
                .getNormal("consultaexterna.perturbacion")
                .siguienteMuestra();
            double horaReal = horaProgramada + perturbacion;

            Paciente paciente = Paciente.conCitaProgramada(
                ++contadorPacientes, horaReal, horaProgramada
            );
            colaPrioridad.encolar(
                Evento.llegadaConsultaExterna(horaReal, paciente)
            );
        }
    }

    // ── Bucle principal ───────────────────────────────────────────────────────

    /**
     * Ejecuta la simulación completa.
     *
     * @return Recolector con todas las métricas acumuladas
     */
    public RecolectorMetricas ejecutar() {
        if (!inicializado) {
            throw new IllegalStateException(
                "El motor no ha sido inicializado. Llamar inicializar() primero."
            );
        }

        enEjecucion = true;
        numeroCorrida++;

        while (!colaPrioridad.estaVacia()
                && !reloj.isSimulacionTerminada()) {

            Evento evento = colaPrioridad.desencolar();
            reloj.avanzarA(evento.getTiempo());
            reloj.registrarEventoProcesado();
            procesarEvento(evento);
        }

        recolectorMetricas.finalizarSimulacion(reloj.getTiempoActual());
        enEjecucion = false;
        return recolectorMetricas;
    }

    /**
     * Despacha un evento al manejador correspondiente.
     *
     * @param evento Evento a procesar
     */
    private void procesarEvento(Evento evento) {
        switch (evento.getTipo()) {
            case LLEGADA_URGENCIAS:
                manejarLlegadaUrgencias(evento);        break;
            case LLEGADA_CONSULTA_EXTERNA:
                manejarLlegadaConsultaExterna(evento);  break;
            case INGRESO_HOSPITALIZACION:
                manejarIngresoHospitalizacion(evento);  break;
            case FIN_TRIAGE:
                manejarFinTriage(evento);               break;
            case FIN_CONSULTA:
                manejarFinConsulta(evento);             break;
            case FIN_OBSERVACION:
                manejarFinObservacion(evento);          break;
            case FIN_ATENCION:
                manejarFinAtencion(evento);             break;
            case ASIGNACION_CAMA:
                manejarAsignacionCama(evento);          break;
            case LIBERACION_CAMA:
                manejarLiberacionCama(evento);          break;
            case LIBERACION_RECURSO:
                manejarLiberacionRecurso(evento);       break;
            case ALTA_PACIENTE:
                manejarAltaPaciente(evento);            break;
            case CITA_PERDIDA:
                manejarCitaPerdida(evento);             break;
            case ABANDONO_COLA:
                manejarAbandonoCola(evento);            break;
            case RECOLECCION_METRICAS:
                manejarRecoleccionMetricas(evento);     break;
            case FIN_SIMULACION:
                manejarFinSimulacion(evento);           break;
            default:
                break;
        }
    }

    // ── Manejadores de llegadas ───────────────────────────────────────────────

    /**
     * Procesa la llegada de un paciente a Urgencias.
     * Crea el paciente, intenta asignar triage o encola.
     * Siempre programa la siguiente llegada (Poisson).
     */
    private void manejarLlegadaUrgencias(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();

        Paciente paciente = evento.getPaciente();
        if (paciente == null) {
            paciente = new Paciente(
                ++contadorPacientes, TipoArea.URGENCIAS, tiempoActual
            );
        }

        paciente.transicionarA(EstadoPaciente.LLEGADA, tiempoActual);
        recolectorMetricas.registrarLlegada(paciente, TipoArea.URGENCIAS);

        // Intentar triage inmediato
        Recurso recurso = urgencias.getRecursoDisponible();
        if (recurso != null && recurso.asignar(tiempoActual)) {
            paciente.setIdRecursoAsignado(recurso.getId());
            paciente.transicionarA(EstadoPaciente.EN_TRIAGE, tiempoActual);

            double duracionTriage = fabrica
                .getExponencial("urgencias.triage")
                .tiempoHastaProximoEvento();
            colaPrioridad.encolar(new Evento(
                TipoEvento.FIN_TRIAGE,
                tiempoActual + duracionTriage,
                paciente, TipoArea.URGENCIAS
            ));
        } else {
            paciente.transicionarA(EstadoPaciente.EN_ESPERA, tiempoActual);
            if (!urgencias.encolar(paciente, tiempoActual)) {
                paciente.transicionarA(EstadoPaciente.ABANDONO, tiempoActual);
                urgencias.registrarAbandono();
                recolectorMetricas.registrarAbandono(paciente);
            }
        }

        // Programar siguiente llegada (Poisson)
        double tiempoSiguiente = tiempoActual + fabrica
            .getExponencial("urgencias.llegadas")
            .tiempoHastaProximoEvento();

        if (tiempoSiguiente < configuracion.getDuracionSimulacion()) {
            colaPrioridad.encolar(new Evento(
                TipoEvento.LLEGADA_URGENCIAS,
                tiempoSiguiente, null, TipoArea.URGENCIAS
            ));
        }
    }

    /**
     * Procesa la llegada de un paciente a Consulta Externa.
     * Verifica si la cita fue perdida o atiende/encola al paciente.
     */
    private void manejarLlegadaConsultaExterna(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        recolectorMetricas.registrarLlegada(paciente,
                TipoArea.CONSULTA_EXTERNA);

        // Cita perdida por retraso
        if (paciente.tieneCitaPerdida(
                configuracion.getUmbralRetrasoMinutos())) {
            paciente.transicionarA(EstadoPaciente.CITA_PERDIDA, tiempoActual);
            consultaExterna.registrarCitaPerdida();
            recolectorMetricas.registrarCitaPerdida(paciente);
            programarReprogramacionCita(tiempoActual);
            return;
        }

        paciente.transicionarA(EstadoPaciente.LLEGADA, tiempoActual);

        Recurso recurso = consultaExterna.getRecursoDisponible();
        if (recurso != null && recurso.asignar(tiempoActual)) {
            paciente.setIdRecursoAsignado(recurso.getId());
            iniciarConsulta(paciente, tiempoActual,
                    TipoArea.CONSULTA_EXTERNA);
        } else {
            paciente.transicionarA(EstadoPaciente.EN_ESPERA, tiempoActual);
            if (!consultaExterna.encolar(paciente, tiempoActual)) {
                paciente.transicionarA(EstadoPaciente.ABANDONO, tiempoActual);
                consultaExterna.registrarAbandono();
                recolectorMetricas.registrarAbandono(paciente);
            }
        }
    }

    /**
     * Procesa el ingreso a Hospitalización derivado desde Urgencias.
     */
    private void manejarIngresoHospitalizacion(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        paciente.setAreaActual(TipoArea.HOSPITALIZACION);
        paciente.transicionarA(EstadoPaciente.INGRESO, tiempoActual);
        recolectorMetricas.registrarLlegada(paciente,
                TipoArea.HOSPITALIZACION);

        Cama cama = hospitalizacion.getCamaLibre();
        if (cama != null) {
            colaPrioridad.encolar(new Evento(
                TipoEvento.ASIGNACION_CAMA,
                tiempoActual, paciente, TipoArea.HOSPITALIZACION
            ));
        } else {
            paciente.transicionarA(EstadoPaciente.EN_ESPERA, tiempoActual);
            if (!hospitalizacion.encolar(paciente, tiempoActual)) {
                paciente.transicionarA(EstadoPaciente.ABANDONO, tiempoActual);
                hospitalizacion.registrarAbandono();
                recolectorMetricas.registrarAbandono(paciente);
            }
        }
    }

    // ── Manejadores de procesos ───────────────────────────────────────────────

    /**
     * Procesa el fin del triage.
     * Asigna prioridad, libera recurso de triage, pasa a consulta o encola.
     */
    private void manejarFinTriage(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        paciente.setPrioridad(cadenaMarkov.determinarPrioridad());
        paciente.setTriageRealizado(true);

        liberarRecurso(urgencias, paciente.getIdRecursoAsignado(),
                tiempoActual);
        paciente.setIdRecursoAsignado(-1);

        // Atender siguiente en cola de triage
        atenderSiguienteEnCola(urgencias, TipoEvento.FIN_TRIAGE,
                "urgencias.triage", tiempoActual);

        // Intentar pasar a consulta
        Recurso recursoConsulta = urgencias.getRecursoDisponible();
        if (recursoConsulta != null && recursoConsulta.asignar(tiempoActual)) {
            paciente.setIdRecursoAsignado(recursoConsulta.getId());
            iniciarConsulta(paciente, tiempoActual, TipoArea.URGENCIAS);
        } else {
            paciente.transicionarA(EstadoPaciente.EN_ESPERA, tiempoActual);
            urgencias.encolar(paciente, tiempoActual);
        }
    }

    /**
     * Procesa el fin de consulta médica (Urgencias y Consulta Externa).
     * Determina siguiente estado via CadenaMarkov y programa próximo evento.
     */
    private void manejarFinConsulta(Evento evento) {
        double tiempoActual  = reloj.getTiempoActual();
        Paciente paciente    = evento.getPaciente();
        TipoArea area        = evento.getArea();
        AreaAtencion areaObj = getArea(area);

        // Pasar área para usar la matriz correcta (urgencias vs consulta externa)
        EstadoPaciente siguienteEstado = cadenaMarkov
            .siguienteEstadoConArea(paciente, EstadoPaciente.EN_CONSULTA, area);

        recolectorMetricas.registrarFinConsulta(paciente, tiempoActual);

        liberarRecurso(areaObj, paciente.getIdRecursoAsignado(), tiempoActual);
        paciente.setIdRecursoAsignado(-1);

        String claveConsulta = area == TipoArea.URGENCIAS
            ? "urgencias.consulta" : "consultaexterna.consulta";
        atenderSiguienteEnCola(areaObj, TipoEvento.FIN_CONSULTA,
                claveConsulta, tiempoActual);

        switch (siguienteEstado) {
            case EN_OBSERVACION:
                paciente.transicionarA(EstadoPaciente.EN_OBSERVACION,
                        tiempoActual);
                double duracionObs = fabrica
                    .getExponencial("urgencias.observacion")
                    .tiempoHastaProximoEvento();
                colaPrioridad.encolar(new Evento(
                    TipoEvento.FIN_OBSERVACION,
                    tiempoActual + duracionObs, paciente, area
                ));
                break;

            case HOSPITALIZADO:
                paciente.setRequiereHospitalizacion(true);
                colaPrioridad.encolar(new Evento(
                    TipoEvento.INGRESO_HOSPITALIZACION,
                    tiempoActual, paciente, TipoArea.HOSPITALIZACION
                ));
                break;

            default:
                colaPrioridad.encolar(new Evento(
                    TipoEvento.ALTA_PACIENTE,
                    tiempoActual, paciente, area
                ));
                break;
        }
    }

    /**
     * Procesa el fin del período de observación.
     */
    private void manejarFinObservacion(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        TipoArea areaObs = evento.getArea();
        EstadoPaciente siguiente = cadenaMarkov
            .siguienteEstadoConArea(paciente,
                EstadoPaciente.EN_OBSERVACION, areaObs);

        if (siguiente == EstadoPaciente.HOSPITALIZADO) {
            paciente.setRequiereHospitalizacion(true);
            colaPrioridad.encolar(new Evento(
                TipoEvento.INGRESO_HOSPITALIZACION,
                tiempoActual, paciente, TipoArea.HOSPITALIZACION
            ));
        } else {
            colaPrioridad.encolar(new Evento(
                TipoEvento.ALTA_PACIENTE,
                tiempoActual, paciente, areaObs
            ));
        }
    }

    /**
     * Procesa el fin de atención en Hospitalización.
     */
    private void manejarFinAtencion(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        // Liberar médico si tenía uno asignado
        if (paciente.getIdRecursoAsignado() >= 0) {
            liberarRecurso(hospitalizacion,
                paciente.getIdRecursoAsignado(), tiempoActual);
            paciente.setIdRecursoAsignado(-1);
        }

        EstadoPaciente siguiente = cadenaMarkov
            .siguienteEstadoConArea(paciente,
                EstadoPaciente.EN_ATENCION, TipoArea.HOSPITALIZACION);

        if (siguiente == EstadoPaciente.EN_OBSERVACION) {
            paciente.transicionarA(EstadoPaciente.EN_OBSERVACION,
                    tiempoActual);
            double duracionObs = fabrica
                .getExponencial("urgencias.observacion")
                .tiempoHastaProximoEvento();
            colaPrioridad.encolar(new Evento(
                TipoEvento.FIN_OBSERVACION,
                tiempoActual + duracionObs,
                paciente, TipoArea.HOSPITALIZACION
            ));
        } else {
            colaPrioridad.encolar(new Evento(
                TipoEvento.ALTA_PACIENTE,
                tiempoActual, paciente, TipoArea.HOSPITALIZACION
            ));
        }
    }

    // ── Manejadores de recursos ───────────────────────────────────────────────

    /**
     * Asigna una cama libre al paciente e inicia su atención.
     */
    private void manejarAsignacionCama(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        Cama cama = hospitalizacion.getCamaLibre();
        if (cama == null) {
            paciente.transicionarA(EstadoPaciente.EN_ESPERA, tiempoActual);
            hospitalizacion.encolar(paciente, tiempoActual);
            return;
        }

        cama.asignar(paciente, tiempoActual);
        paciente.setCamaAsignada(cama);
        paciente.transicionarA(EstadoPaciente.ASIGNADO, tiempoActual);

        // Intentar asignar médico — si no hay disponible, usar el primero
        // (en hospitalización el médico rota entre pacientes, no se bloquea)
        Recurso recurso = hospitalizacion.getRecursoDisponible();
        if (recurso == null && hospitalizacion.getContadorRecursos() > 0) {
            recurso = hospitalizacion.getRecursos()[0];
        }
        if (recurso != null) {
            recurso.asignar(tiempoActual);
            paciente.setIdRecursoAsignado(recurso.getId());
        }
        paciente.transicionarA(EstadoPaciente.EN_ATENCION, tiempoActual);

        // Usar estancia (4320 min ~ 3 días) no atención (30 min)
        // La estancia es el tiempo total que el paciente permanece hospitalizado
        double duracion = fabrica
            .getExponencial("hospitalizacion.estancia")
            .tiempoHastaProximoEvento();
        colaPrioridad.encolar(new Evento(
            TipoEvento.FIN_ATENCION,
            tiempoActual + duracion,
            paciente, TipoArea.HOSPITALIZACION
        ));

        recolectorMetricas.registrarAsignacionCama(paciente, cama);
    }

    /**
     * Completa la limpieza de camas y atiende a pacientes en espera.
     */
    private void manejarLiberacionCama(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();

        Cama[] camas = hospitalizacion.getCamas();
        for (int i = 0; i < hospitalizacion.getContadorCamas(); i++) {
            if (camas[i].estaEnLimpieza()) {
                camas[i].completarLimpieza(tiempoActual);
            }
        }

        recolectorMetricas.registrarLiberacionCama(tiempoActual);

        if (hospitalizacion.getTamanioCola() > 0) {
            Paciente siguiente =
                hospitalizacion.desencolar(tiempoActual);
            if (siguiente != null) {
                colaPrioridad.encolar(new Evento(
                    TipoEvento.ASIGNACION_CAMA,
                    tiempoActual, siguiente, TipoArea.HOSPITALIZACION
                ));
            }
        }
    }

    /**
     * Libera un recurso genérico y atiende al siguiente en cola.
     */
    private void manejarLiberacionRecurso(Evento evento) {
        double tiempoActual  = reloj.getTiempoActual();
        AreaAtencion areaObj = getArea(evento.getArea());

        if (areaObj.getTamanioCola() > 0) {
            Paciente siguiente = areaObj.desencolar(tiempoActual);
            if (siguiente != null) {
                Recurso recurso = areaObj.getRecursoDisponible();
                if (recurso != null && recurso.asignar(tiempoActual)) {
                    siguiente.setIdRecursoAsignado(recurso.getId());
                    iniciarConsulta(siguiente, tiempoActual,
                            evento.getArea());
                }
            }
        }
    }

    // ── Manejadores de salida ─────────────────────────────────────────────────

    /**
     * Da de alta a un paciente, inicia limpieza de cama si aplica
     * y registra todas sus métricas finales.
     */
    private void manejarAltaPaciente(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();
        TipoArea area       = evento.getArea();

        paciente.transicionarA(EstadoPaciente.ALTA, tiempoActual);

        // Iniciar limpieza de cama si tenía una asignada
        if (paciente.getCamaAsignada() != null) {
            Cama cama = paciente.getCamaAsignada();
            cama.iniciarLimpieza(tiempoActual);
            paciente.setCamaAsignada(null);

            double tiempoLimpieza = fabrica
                .getExponencial("hospitalizacion.liberacion")
                .tiempoHastaProximoEvento();
            colaPrioridad.encolar(new Evento(
                TipoEvento.LIBERACION_CAMA,
                tiempoActual + tiempoLimpieza,
                paciente, TipoArea.HOSPITALIZACION
            ));
        }

        getArea(area).registrarEspera(paciente.getTiempoEspera());
        recolectorMetricas.registrarAlta(paciente, area, tiempoActual);
    }

    /**
     * Registra una cita perdida y programa reprogramación.
     */
    private void manejarCitaPerdida(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();

        paciente.transicionarA(EstadoPaciente.CITA_PERDIDA, tiempoActual);
        consultaExterna.registrarCitaPerdida();
        recolectorMetricas.registrarCitaPerdida(paciente);
        programarReprogramacionCita(tiempoActual);
    }

    /**
     * Registra el abandono de un paciente de la cola.
     */
    private void manejarAbandonoCola(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        Paciente paciente   = evento.getPaciente();
        TipoArea area       = evento.getArea();

        paciente.transicionarA(EstadoPaciente.ABANDONO, tiempoActual);
        getArea(area).registrarAbandono();
        recolectorMetricas.registrarAbandono(paciente);
    }

    // ── Manejadores administrativos ───────────────────────────────────────────

    /**
     * Recolecta métricas periódicas y programa la siguiente recolección.
     * También programa las citas del siguiente día.
     */
    private void manejarRecoleccionMetricas(Evento evento) {
        double tiempoActual = reloj.getTiempoActual();
        recolectorMetricas.recolectarPeriodicamente(tiempoActual);
        reloj.registrarRecoleccion();

        double proximaRecoleccion = tiempoActual
            + configuracion.getPeriodoRecoleccion();
        if (proximaRecoleccion <= configuracion.getDuracionSimulacion()) {
            colaPrioridad.encolar(
                Evento.recoleccionMetricas(proximaRecoleccion)
            );
        }

        // Programar citas del siguiente día
        programarCitasDia(tiempoActual);
    }

    /**
     * Finaliza la simulación con una última recolección de métricas.
     */
    private void manejarFinSimulacion(Evento evento) {
        recolectorMetricas.recolectarPeriodicamente(
            reloj.getTiempoActual()
        );
    }

    // ── Helpers internos ──────────────────────────────────────────────────────

    /**
     * Inicia una consulta médica: transiciona al paciente a EN_CONSULTA
     * y programa el evento FIN_CONSULTA con tiempo exponencial.
     */
    private void iniciarConsulta(Paciente paciente, double tiempoActual,
            TipoArea area) {
        paciente.transicionarA(EstadoPaciente.EN_CONSULTA, tiempoActual);

        String clave = area == TipoArea.URGENCIAS
            ? "urgencias.consulta" : "consultaexterna.consulta";

        double duracion = fabrica
            .getExponencial(clave)
            .tiempoHastaProximoEvento();

        colaPrioridad.encolar(new Evento(
            TipoEvento.FIN_CONSULTA,
            tiempoActual + duracion, paciente, area
        ));
    }

    /**
     * Libera el recurso con el ID dado dentro del área indicada.
     */
    private void liberarRecurso(AreaAtencion area, int idRecurso,
            double tiempoActual) {
        if (idRecurso < 0) return;
        Recurso[] recursos = area.getRecursos();
        for (int i = 0; i < area.getContadorRecursos(); i++) {
            if (recursos[i].getId() == idRecurso) {
                recursos[i].liberar(tiempoActual);
                return;
            }
        }
    }

    /**
     * Si hay cola en el área y hay recurso disponible, desencola al
     * siguiente paciente y programa su próximo evento de proceso.
     */
    private void atenderSiguienteEnCola(AreaAtencion area,
            TipoEvento tipoEvento, String claveDistribucion,
            double tiempoActual) {
        if (area.getTamanioCola() == 0) return;

        Recurso recurso = area.getRecursoDisponible();
        if (recurso == null) return;

        Paciente siguiente = area.desencolar(tiempoActual);
        if (siguiente == null) return;

        if (recurso.asignar(tiempoActual)) {
            siguiente.setIdRecursoAsignado(recurso.getId());
            double duracion = fabrica
                .getExponencial(claveDistribucion)
                .tiempoHastaProximoEvento();
            colaPrioridad.encolar(new Evento(
                tipoEvento,
                tiempoActual + duracion,
                siguiente, area.getTipo()
            ));
        }
    }

    /**
     * Programa una cita reprogramada para el día siguiente.
     */
    private void programarReprogramacionCita(double tiempoActual) {
        double horaNueva = tiempoActual + Reloj.MINUTOS_POR_DIA;
        if (horaNueva >= configuracion.getDuracionSimulacion()) return;

        double perturbacion = fabrica
            .getNormal("consultaexterna.perturbacion")
            .siguienteMuestra();

        Paciente paciente = Paciente.conCitaProgramada(
            ++contadorPacientes, horaNueva + perturbacion, horaNueva
        );
        colaPrioridad.encolar(
            Evento.llegadaConsultaExterna(
                horaNueva + perturbacion, paciente)
        );
    }

    /**
     * Retorna el objeto AreaAtencion correspondiente al TipoArea dado.
     */
    private AreaAtencion getArea(TipoArea tipo) {
        if (tipo == null) return urgencias;
        switch (tipo) {
            case URGENCIAS:        return urgencias;
            case CONSULTA_EXTERNA: return consultaExterna;
            case HOSPITALIZACION:  return hospitalizacion;
            default:               return urgencias;
        }
    }

    // ── Reinicio para múltiples simulaciones ──────────────────────────────────

    /**
     * Reinicia el motor para una nueva corrida independiente.
     * Mantiene la configuración pero resetea todo el estado interno.
     */
    public void reiniciar() {
        colaPrioridad.reiniciar();
        reloj.reiniciar();
        fabrica.reiniciarCompleto();
        urgencias.reiniciar();
        consultaExterna.reiniciar();
        hospitalizacion.reiniciar();
        recolectorMetricas.reiniciar();
        Evento.reiniciarContador();

        contadorPacientes = 0;
        enEjecucion       = false;

        fabrica.crearParaUrgencias(
            configuracion.getLambdaLlegadasUrgencias(),
            configuracion.getMediaTriageUrgencias(),
            configuracion.getMediaConsultaUrgencias(),
            configuracion.getMediaObservacionUrgencias()
        );
        fabrica.crearParaConsultaExterna(
            configuracion.getSigmaPerturbacionCitas(),
            configuracion.getMediaConsultaExterna()
        );
        fabrica.crearParaHospitalizacion(
            configuracion.getMediaEstanciaHospitalizacion(),
            configuracion.getMediaLiberacionCama(),
            configuracion.getMediaAtencionHospitalizacion()
        );

        programarEventosIniciales();
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public Reloj getReloj()                    { return reloj; }
    public ColaPrioridad getColaPrioridad()     { return colaPrioridad; }
    public RecolectorMetricas getRecolector()   { return recolectorMetricas; }
    public AreaAtencion getUrgencias()          { return urgencias; }
    public AreaAtencion getConsultaExterna()    { return consultaExterna; }
    public AreaAtencion getHospitalizacion()    { return hospitalizacion; }
    public int getNumeroCorrida()               { return numeroCorrida; }
    public int getContadorPacientes()           { return contadorPacientes; }
    public boolean isInicializado()             { return inicializado; }
    public boolean isEnEjecucion()              { return enEjecucion; }
    public ConfiguracionSimulacion getConfiguracion() { return configuracion; }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "MotorSimulacion[corrida=%d, %s, cola=%d, pacientes=%d]",
            numeroCorrida,
            reloj != null ? reloj.toString() : "sin reloj",
            colaPrioridad != null ? colaPrioridad.getTamanio() : 0,
            contadorPacientes
        );
    }
}