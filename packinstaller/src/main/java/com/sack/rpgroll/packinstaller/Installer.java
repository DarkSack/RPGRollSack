package com.sack.rpgroll.packinstaller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Aplica un {@link Plan} ya revisado.
 *
 * <p>No decide nada: todo lo decidió el planificador. Acá solo se copia, y por
 * eso es la única clase que escribe en el disco del comprador.
 */
final class Installer {

    /** Resultado, para el informe final. */
    record Resultado(int copiados, int reemplazados, int omitidos, Path copiaDeSeguridad,
                     List<String> fallos) {

        boolean todoBien() {
            return fallos.isEmpty();
        }
    }

    private final PackSource pack;

    Installer(PackSource pack) {
        this.pack = pack;
    }

    /**
     * @param progreso recibe el nombre de cada archivo según se va copiando
     */
    Resultado instalar(Plan plan, Consumer<String> progreso) {
        if (plan.tieneErrores()) {
            return new Resultado(0, 0, plan.entradas().size(), null, plan.avisos().stream()
                    .filter(aviso -> aviso.nivel() == Plan.Aviso.Nivel.ERROR)
                    .map(Plan.Aviso::mensaje)
                    .toList());
        }
        List<String> fallos = new ArrayList<>();
        List<Plan.Entrada> aInstalar = plan.aInstalar();
        Path respaldo = null;

        int copiados = 0;
        int reemplazados = 0;

        for (Plan.Entrada entrada : aInstalar) {
            try {
                Path relativa = plan.carpetaPlugins().relativize(entrada.destino());
                Path destino = entrada.destinoReal();
                comprobarMismoDestino(plan, relativa, destino);
                if (!Files.isDirectory(plan.carpetaReal().resolve(entrada.plugin()))) {
                    throw new IOException("La carpeta del plugin ya no existe.");
                }
                boolean reemplaza = entrada.accion() == Plan.Accion.REEMPLAZA;
                if (reemplaza) {
                    if (respaldo == null) {
                        respaldo = carpetaDeRespaldo(plan.carpetaReal());
                    }
                    respaldar(destino, relativa, respaldo);
                }

                Files.createDirectories(destino.getParent());
                comprobarMismoDestino(plan, relativa, destino);

                Path temporal = Files.createTempFile(destino.getParent(), "rpgroll-", ".rpgroll-tmp");
                try {
                    Files.write(temporal, pack.leer(entrada.archivo()), LinkOption.NOFOLLOW_LINKS);
                    comprobarMismoDestino(plan, relativa, destino);
                    if (reemplaza) {
                        Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
                    } else {
                        Files.move(temporal, destino);
                    }
                } finally {
                    Files.deleteIfExists(temporal);
                }

                if (reemplaza) {
                    reemplazados++;
                } else {
                    copiados++;
                }

                progreso.accept(entrada.archivo().rutaRelativa());
            } catch (IOException error) {
                fallos.add(entrada.archivo().rutaRelativa() + ": " + mensajeDe(error));
            }
        }

        int omitidos = (int) plan.entradas().stream()
                .filter(entrada -> !entrada.accion().instala())
                .count();

        return new Resultado(copiados, reemplazados, omitidos, respaldo, fallos);
    }

    private static Path verificar(Plan plan, Path relativa) throws IOException {
        if (!plan.carpetaPlugins().toRealPath().equals(plan.carpetaReal())) {
            throw new IOException("La carpeta de plugins cambió desde la revisión.");
        }
        return Destino.resolver(plan.carpetaReal(), relativa);
    }

    private static void comprobarMismoDestino(Plan plan, Path relativa, Path destino) throws IOException {
        if (!verificar(plan, relativa).equals(destino)) {
            throw new IOException("El destino cambió desde que empezó la copia.");
        }
    }

    /**
     * Guarda una copia del archivo que se va a pisar.
     *
     * <p>Se conserva la estructura de carpetas dentro del respaldo para poder
     * restaurar arrastrando la carpeta entera de vuelta a {@code plugins/}.
     */
    private void respaldar(Path original, Path relativa, Path respaldo) throws IOException {
        Path copia = Destino.resolver(respaldo, relativa);

        Files.createDirectories(copia.getParent());
        Files.copy(original, copia);
    }

    private static Path carpetaDeRespaldo(Path carpetaPlugins) throws IOException {
        String marca = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));

        // Junto a plugins/, no dentro: una carpeta ahí dentro haría que el
        // servidor intentara cargarla como si fuera un plugin.
        Path padre = carpetaPlugins.getParent() == null ? carpetaPlugins : carpetaPlugins.getParent();
        return Files.createTempDirectory(padre, "rpgroll-respaldo-" + marca + "-");
    }

    private static String mensajeDe(IOException error) {
        String mensaje = error.getMessage();
        return mensaje == null || mensaje.isBlank() ? error.getClass().getSimpleName() : mensaje;
    }
}
