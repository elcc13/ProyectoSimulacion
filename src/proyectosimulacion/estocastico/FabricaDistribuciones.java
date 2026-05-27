package proyectosimulacion.estocastico;

/**
 * Fábrica centralizada para crear y gestionar todas las distribuciones
 * probabilísticas del simulador hospitalario.
 *
 * Propósito:
 *   En lugar de que cada clase del sistema cree sus propias distribuciones
 *   con generadores independientes, esta fábrica garantiza que todas las
 *   distribuciones compartan un mismo GeneradorAleatorio base (o derivados
 *   controlados de él), manteniendo la reproducibilidad de la simulación.
 *
 * Patrón utilizado: Factory Method + registro de instancias.
 *   - Crea distribuciones con parámetros predefinidos para cada área
 *   - Registra cada distribución creada bajo un nombre clave
 *   - Permite recuperar distribuciones por nombre desde cualquier parte
 *
 * Uso típico:
 *   FabricaDistribuciones fabrica = new FabricaDistribuciones(12345L);
 *   fabrica.crearParaUrgencias(4.0);   // 4 llegadas/hora
 *   DistribucionExponencial llegadas =
 *       fabrica.getExponencial("urgencias.llegadas");
 *
 */
public class FabricaDistribuciones {

    // ── Tamaño máximo del registro ────────────────────────────────────────────
    private static final int MAX_DISTRIBUCIONES = 64;

    // ── Generador base del sistema ────────────────────────────────────────────
    private GeneradorAleatorio generadorBase;

    // ── Registro de distribuciones (arreglos paralelos, sin HashMap) ──────────
    private String[]                  nombresExp;
    private DistribucionExponencial[] registroExp;
    private int                       countExp;

    private String[]                  nombresPoisson;
    private DistribucionPoisson[]     registroPoisson;
    private int                       countPoisson;

    private String[]                  nombresNormal;
    private DistribucionNormal[]      registroNormal;
    private int                       countNormal;

    // ── Offset entre generadores derivados ───────────────────────────────────
    // Cada distribución nueva avanza el generador base este número de pasos,
    // garantizando secuencias no solapadas entre distribuciones.
    private static final long OFFSET_DERIVADO = 100_000L;
    private int contadorDerivados;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal con semilla explícita.
     * Usar la misma semilla reproduce exactamente la misma simulación.
     *
     * @param semilla Semilla maestra del sistema
     */
    public FabricaDistribuciones(long semilla) {
        this.generadorBase     = new GeneradorAleatorio(semilla);
        this.contadorDerivados = 0;

        this.nombresExp    = new String[MAX_DISTRIBUCIONES];
        this.registroExp   = new DistribucionExponencial[MAX_DISTRIBUCIONES];
        this.countExp      = 0;

        this.nombresPoisson   = new String[MAX_DISTRIBUCIONES];
        this.registroPoisson  = new DistribucionPoisson[MAX_DISTRIBUCIONES];
        this.countPoisson     = 0;

        this.nombresNormal    = new String[MAX_DISTRIBUCIONES];
        this.registroNormal   = new DistribucionNormal[MAX_DISTRIBUCIONES];
        this.countNormal      = 0;
    }

    /**
     * Constructor con semilla basada en tiempo del sistema.
     * Produce simulaciones no reproducibles (útil en producción).
     */
    public FabricaDistribuciones() {
        this(System.currentTimeMillis());
    }

    // ── Creación de distribuciones individuales ───────────────────────────────

    /**
     * Crea y registra una DistribucionExponencial bajo el nombre dado.
     *
     * @param nombre Clave de registro (ej: "urgencias.llegadas")
     * @param lambda Tasa de la distribución
     * @return La distribución creada
     */
    public DistribucionExponencial crearExponencial(String nombre, double lambda) {
        validarNombre(nombre);
        GeneradorAleatorio gen = crearGeneradorDerivado();
        DistribucionExponencial dist = new DistribucionExponencial(lambda, gen);
        registrarExp(nombre, dist);
        return dist;
    }

    /**
     * Crea y registra una DistribucionExponencial desde la media directamente.
     *
     * @param nombre Clave de registro
     * @param media  Tiempo promedio en unidades del sistema
     * @return La distribución creada
     */
    public DistribucionExponencial crearExponencialDesdeMedia(
            String nombre, double media) {
        validarNombre(nombre);
        GeneradorAleatorio gen = crearGeneradorDerivado();
        DistribucionExponencial dist =
            DistribucionExponencial.desdeMedia(media, gen);
        registrarExp(nombre, dist);
        return dist;
    }

    /**
     * Crea y registra una DistribucionPoisson.
     *
     * @param nombre Clave de registro
     * @param lambda Número esperado de eventos por intervalo
     * @return La distribución creada
     */
    public DistribucionPoisson crearPoisson(String nombre, double lambda) {
        validarNombre(nombre);
        GeneradorAleatorio gen = crearGeneradorDerivado();
        DistribucionPoisson dist = new DistribucionPoisson(lambda, gen);
        registrarPoisson(nombre, dist);
        return dist;
    }

    /**
     * Crea y registra una DistribucionNormal.
     *
     * @param nombre Clave de registro
     * @param mu     Media
     * @param sigma  Desviación estándar
     * @return La distribución creada
     */
    public DistribucionNormal crearNormal(
            String nombre, double mu, double sigma) {
        validarNombre(nombre);
        GeneradorAleatorio gen = crearGeneradorDerivado();
        DistribucionNormal dist = new DistribucionNormal(mu, sigma, gen);
        registrarNormal(nombre, dist);
        return dist;
    }

    // ── Métodos de conveniencia por área hospitalaria ─────────────────────────

    /**
     * Crea todas las distribuciones necesarias para el área de Urgencias.
     *
     * Distribuciones creadas:
     *   - urgencias.llegadas      : Exponencial(lambda) — tiempos entre llegadas
     *   - urgencias.triage        : Exponencial desde media — duración del triage
     *   - urgencias.consulta      : Exponencial desde media — duración de consulta
     *   - urgencias.observacion   : Exponencial desde media — tiempo en observación
     *   - urgencias.llegadasCount : Poisson(lambda)  — conteo de llegadas
     *
     * @param lambdaLlegadas    Tasa de llegadas (pacientes/hora)
     * @param mediaTriage       Tiempo promedio de triage (minutos)
     * @param mediaConsulta     Tiempo promedio de consulta (minutos)
     * @param mediaObservacion  Tiempo promedio en observación (minutos)
     */
    public void crearParaUrgencias(double lambdaLlegadas,
                                   double mediaTriage,
                                   double mediaConsulta,
                                   double mediaObservacion) {
        crearExponencial("urgencias.llegadas", lambdaLlegadas);
        crearExponencialDesdeMedia("urgencias.triage", mediaTriage);
        crearExponencialDesdeMedia("urgencias.consulta", mediaConsulta);
        crearExponencialDesdeMedia("urgencias.observacion", mediaObservacion);
        crearPoisson("urgencias.llegadasCount", lambdaLlegadas);
    }

    /**
     * Crea todas las distribuciones necesarias para Consulta Externa.
     *
     * Distribuciones creadas:
     *   - consultaexterna.perturbacion : Normal(0, sigmaPerturbacion)
     *   - consultaexterna.consulta     : Exponencial desde media
     *
     * Nota: en consulta externa no hay proceso Poisson de llegadas —
     * los pacientes llegan por cita programada con perturbación Normal.
     *
     * @param sigmaPerturbacion Desviación estándar de la perturbación (minutos)
     *                          Según enunciado: 10 minutos
     * @param mediaConsulta     Tiempo promedio de consulta (minutos)
     */
    public void crearParaConsultaExterna(double sigmaPerturbacion,
                                         double mediaConsulta) {
        crearNormal("consultaexterna.perturbacion", 0.0, sigmaPerturbacion);
        crearExponencialDesdeMedia("consultaexterna.consulta", mediaConsulta);
    }

    /**
     * Crea todas las distribuciones necesarias para Hospitalización.
     *
     * Distribuciones creadas:
     *   - hospitalizacion.estancia    : Exponencial desde media — duración estancia
     *   - hospitalizacion.liberacion  : Exponencial desde media — tiempo liberación cama
     *   - hospitalizacion.atencion    : Exponencial desde media — tiempo de atención
     *
     * @param mediaEstancia   Tiempo promedio de estancia (horas o días)
     * @param mediaLiberacion Tiempo promedio para liberar cama tras alta (minutos)
     * @param mediaAtencion   Tiempo promedio de atención médica (minutos)
     */
    public void crearParaHospitalizacion(double mediaEstancia,
                                          double mediaLiberacion,
                                          double mediaAtencion) {
        crearExponencialDesdeMedia("hospitalizacion.estancia", mediaEstancia);
        crearExponencialDesdeMedia("hospitalizacion.liberacion", mediaLiberacion);
        crearExponencialDesdeMedia("hospitalizacion.atencion", mediaAtencion);
    }

    // ── Recuperación de distribuciones ────────────────────────────────────────

    /**
     * Recupera una DistribucionExponencial registrada por nombre.
     *
     * @param nombre Clave de registro
     * @return La distribución, o null si no existe
     */
    public DistribucionExponencial getExponencial(String nombre) {
        for (int i = 0; i < countExp; i++) {
            if (nombresExp[i].equals(nombre)) return registroExp[i];
        }
        return null;
    }

    /**
     * Recupera una DistribucionPoisson registrada por nombre.
     *
     * @param nombre Clave de registro
     * @return La distribución, o null si no existe
     */
    public DistribucionPoisson getPoisson(String nombre) {
        for (int i = 0; i < countPoisson; i++) {
            if (nombresPoisson[i].equals(nombre)) return registroPoisson[i];
        }
        return null;
    }

    /**
     * Recupera una DistribucionNormal registrada por nombre.
     *
     * @param nombre Clave de registro
     * @return La distribución, o null si no existe
     */
    public DistribucionNormal getNormal(String nombre) {
        for (int i = 0; i < countNormal; i++) {
            if (nombresNormal[i].equals(nombre)) return registroNormal[i];
        }
        return null;
    }

    // ── Reinicio para múltiples simulaciones ──────────────────────────────────

    /**
     * Reinicia el generador base a su semilla original y limpia todos
     * los registros de distribuciones.
     *
     * Llamar este método entre corridas independientes garantiza que
     * cada simulación use exactamente la misma secuencia de números.
     */
    public void reiniciarCompleto() {
        generadorBase.reiniciar();
        contadorDerivados = 0;

        for (int i = 0; i < countExp;     i++) registroExp[i]     = null;
        for (int i = 0; i < countPoisson; i++) registroPoisson[i]  = null;
        for (int i = 0; i < countNormal;  i++) registroNormal[i]   = null;

        countExp      = 0;
        countPoisson  = 0;
        countNormal   = 0;
    }

    /**
     * Reinicia solo las estadísticas muestrales de todas las distribuciones,
     * sin recrearlas. Útil entre réplicas de la misma simulación.
     */
    public void reiniciarEstadisticas() {
        for (int i = 0; i < countExp;     i++) registroExp[i].reiniciarEstadisticas();
        for (int i = 0; i < countPoisson; i++) registroPoisson[i].reiniciarEstadisticas();
        for (int i = 0; i < countNormal;  i++) registroNormal[i].reiniciarEstadisticas();
    }

    // ── Reporte de estado ─────────────────────────────────────────────────────

    /**
     * Genera un resumen de todas las distribuciones registradas.
     * Muestra nombre, tipo y estadísticas muestrales de cada una.
     *
     * @return String con el reporte completo
     */
    public String generarReporte() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== FabricaDistribuciones — Reporte ===\n");
        sb.append(String.format("Semilla base: %d\n",
            generadorBase.getSemillaOriginal()));
        sb.append(String.format("Derivados creados: %d\n\n",
            contadorDerivados));

        sb.append("-- Exponenciales (").append(countExp).append(") --\n");
        for (int i = 0; i < countExp; i++) {
            sb.append("  [").append(nombresExp[i]).append("] ")
              .append(registroExp[i].toString()).append("\n");
        }

        sb.append("\n-- Poisson (").append(countPoisson).append(") --\n");
        for (int i = 0; i < countPoisson; i++) {
            sb.append("  [").append(nombresPoisson[i]).append("] ")
              .append(registroPoisson[i].toString()).append("\n");
        }

        sb.append("\n-- Normales (").append(countNormal).append(") --\n");
        for (int i = 0; i < countNormal; i++) {
            sb.append("  [").append(nombresNormal[i]).append("] ")
              .append(registroNormal[i].toString()).append("\n");
        }

        return sb.toString();
    }

    // ── Helpers internos ──────────────────────────────────────────────────────

    /**
     * Crea un GeneradorAleatorio derivado con offset único.
     * Garantiza que cada distribución tenga su propia subsecuencia
     * no solapada con las demás.
     */
    private GeneradorAleatorio crearGeneradorDerivado() {
        GeneradorAleatorio derivado = generadorBase.crearDerivado(
            contadorDerivados * OFFSET_DERIVADO
        );
        contadorDerivados++;
        return derivado;
    }

    /** Valida que el nombre no sea nulo ni vacío */
    private void validarNombre(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            throw new IllegalArgumentException(
                "El nombre de la distribución no puede ser nulo o vacío."
            );
        }
    }

    /** Registra una exponencial en el arreglo paralelo */
    private void registrarExp(String nombre, DistribucionExponencial dist) {
        if (countExp >= MAX_DISTRIBUCIONES) {
            throw new IllegalStateException(
                "Se alcanzó el límite de distribuciones exponenciales: "
                + MAX_DISTRIBUCIONES
            );
        }
        nombresExp[countExp]  = nombre;
        registroExp[countExp] = dist;
        countExp++;
    }

    /** Registra una Poisson en el arreglo paralelo */
    private void registrarPoisson(String nombre, DistribucionPoisson dist) {
        if (countPoisson >= MAX_DISTRIBUCIONES) {
            throw new IllegalStateException(
                "Se alcanzó el límite de distribuciones Poisson: "
                + MAX_DISTRIBUCIONES
            );
        }
        nombresPoisson[countPoisson]  = nombre;
        registroPoisson[countPoisson] = dist;
        countPoisson++;
    }

    /** Registra una Normal en el arreglo paralelo */
    private void registrarNormal(String nombre, DistribucionNormal dist) {
        if (countNormal >= MAX_DISTRIBUCIONES) {
            throw new IllegalStateException(
                "Se alcanzó el límite de distribuciones normales: "
                + MAX_DISTRIBUCIONES
            );
        }
        nombresNormal[countNormal]  = nombre;
        registroNormal[countNormal] = dist;
        countNormal++;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public GeneradorAleatorio getGeneradorBase() {
        return generadorBase;
    }

    public int getTotalDistribuciones() {
        return countExp + countPoisson + countNormal;
    }

    @Override
    public String toString() {
        return String.format(
            "FabricaDistribuciones[semilla=%d, total=%d " +
            "(exp=%d, poisson=%d, normal=%d)]",
            generadorBase.getSemillaOriginal(),
            getTotalDistribuciones(),
            countExp, countPoisson, countNormal
        );
    }
}