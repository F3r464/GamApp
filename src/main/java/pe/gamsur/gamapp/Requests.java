package pe.gamsur.gamapp;

import jakarta.validation.constraints.*;

record SalidaRequest(
    @NotNull Long objetoId,
    @NotBlank @Size(max = 120) String persona,
    @Size(max = 15) String dni,
    @Min(1) int cantidad,
    boolean checkEncargado,
    @NotBlank @Size(max = 120) String encargado,
    @Size(max = 500) String comentarios) {}

record DevolucionRequest(
    @Min(0) int cantidadDevuelta,
    @Pattern(regexp = "BUENO|DANADO") String estadoObjeto,
    @Size(max = 500) String observaciones,
    @NotBlank @Size(max = 120) String recibidoPor) {}

record ObjetoRequest(
    @NotBlank @Size(max = 30) String codigo,
    @NotBlank @Size(max = 200) String descripcion,
    @Min(0) int stock) {}
