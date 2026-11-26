package pe.gamsur.gamapp;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class InventarioController {

    private final InventarioService service;

    public InventarioController(InventarioService service) {
        this.service = service;
    }

    @GetMapping("/objetos")
    public List<Map<String, Object>> objetos() { return service.objetos(); }

    @PostMapping("/objetos")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearObjeto(@Valid @RequestBody ObjetoRequest r) { return service.crearObjeto(r); }

    @GetMapping("/objetos/{id}/historial")
    public List<Map<String, Object>> historial(@PathVariable long id) { return service.historial(id); }

    @GetMapping("/salidas")
    public List<Map<String, Object>> salidas(@RequestParam(required = false) String estado) {
        return service.salidas(estado);
    }

    @GetMapping("/salidas/{id}")
    public Map<String, Object> salida(@PathVariable long id) { return service.salida(id); }

    @PostMapping("/salidas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registrarSalida(@Valid @RequestBody SalidaRequest r) {
        return service.registrarSalida(r);
    }

    @PostMapping("/salidas/{id}/devolucion")
    public Map<String, Object> devolver(@PathVariable long id, @Valid @RequestBody DevolucionRequest r) {
        return service.registrarDevolucion(id, r);
    }

    @GetMapping("/incidencias")
    public List<Map<String, Object>> incidencias(@RequestParam(required = false) String tipo) {
        return service.incidencias(tipo);
    }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> validacion(org.springframework.web.bind.MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
            .map(f -> f.getField() + ": " + f.getDefaultMessage()).findFirst().orElse("Datos inválidos");
        return ResponseEntity.badRequest().body(Map.of("error", msg));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> estado(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", e.getReason()));
    }
}
