package pe.gamsur.gamapp;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class InventarioService {

    private final JdbcTemplate jdbc;

    public InventarioService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- Consultas ----------

    public List<Map<String, Object>> objetos() {
        return jdbc.queryForList("select id, codigo, descripcion, stock from objetos order by codigo");
    }

    public List<Map<String, Object>> salidas(String estado) {
        String sql = """
            select s.id, o.codigo, s.persona, s.dni, s.cantidad, s.descripcion, s.fecha_retiro,
                   s.fecha_retorno, s.check_encargado, s.encargado, s.comentarios, s.estado
            from salidas s join objetos o on o.id = s.objeto_id
            """ + (estado != null ? " where s.estado = ?" : "") + " order by s.id desc";
        return estado != null ? jdbc.queryForList(sql, estado) : jdbc.queryForList(sql);
    }

    public Map<String, Object> salida(long id) {
        List<Map<String, Object>> r = jdbc.queryForList("""
            select s.id, o.codigo, s.persona, s.dni, s.cantidad, s.descripcion, s.fecha_retiro,
                   s.fecha_retorno, s.check_encargado, s.encargado, s.comentarios, s.estado
            from salidas s join objetos o on o.id = s.objeto_id where s.id = ?
            """, id);
        if (r.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Salida no encontrada");
        return r.get(0);
    }

    public List<Map<String, Object>> incidencias(String tipo) {
        String sql = """
            select i.id, i.salida_id, i.tipo, i.cantidad, i.detalle, i.fecha,
                   s.persona, s.descripcion
            from incidencias i join salidas s on s.id = i.salida_id
            """ + (tipo != null ? " where i.tipo = ?" : "") + " order by i.id desc";
        return tipo != null ? jdbc.queryForList(sql, tipo) : jdbc.queryForList(sql);
    }

    public List<Map<String, Object>> historial(long objetoId) {
        return jdbc.queryForList("""
            select s.id, s.persona, s.cantidad, s.fecha_retiro, s.fecha_retorno, s.estado, s.comentarios,
                   d.estado_objeto, d.observaciones
            from salidas s left join devoluciones d on d.salida_id = s.id
            where s.objeto_id = ? order by s.id desc
            """, objetoId);
    }

    // ---------- 10.1 Registro de salida ----------

    @Transactional
    public Map<String, Object> registrarSalida(SalidaRequest r) {
        if (!r.checkEncargado()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El encargado de turno debe validar (check) la salida antes de guardarla");
        }
        // bloquea la fila para evitar retiros simultáneos sobre el mismo stock
        List<Map<String, Object>> o = jdbc.queryForList(
            "select descripcion, stock from objetos where id = ? for update", r.objetoId());
        if (o.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Objeto no existe");
        int stock = ((Number) o.get(0).get("stock")).intValue();
        if (r.cantidad() > stock) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Stock insuficiente: disponible " + stock + ", solicitado " + r.cantidad());
        }
        String descripcion = (String) o.get(0).get("descripcion"); // autocompletado desde la BD

        Long id = jdbc.queryForObject("""
            insert into salidas (objeto_id, persona, dni, cantidad, descripcion, check_encargado, encargado, comentarios)
            values (?,?,?,?,?,true,?,?) returning id
            """, Long.class, r.objetoId(), r.persona().trim(), r.dni(), r.cantidad(),
            descripcion, r.encargado().trim(), r.comentarios());
        jdbc.update("update objetos set stock = stock - ? where id = ?", r.cantidad(), r.objetoId());
        return salida(id);
    }

    // ---------- 10.2 Registro de devolución ----------

    @Transactional
    public Map<String, Object> registrarDevolucion(long salidaId, DevolucionRequest r) {
        List<Map<String, Object>> s = jdbc.queryForList(
            "select objeto_id, cantidad, estado from salidas where id = ? for update", salidaId);
        if (s.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Salida no encontrada");
        if (!"PENDIENTE".equals(s.get(0).get("estado"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta salida ya tiene devolución registrada");
        }
        long objetoId = ((Number) s.get(0).get("objeto_id")).longValue();
        int cantidad = ((Number) s.get(0).get("cantidad")).intValue();
        if (r.cantidadDevuelta() > cantidad) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "No se puede devolver más de lo retirado (" + cantidad + ")");
        }

        jdbc.update("""
            insert into devoluciones (salida_id, cantidad_devuelta, estado_objeto, observaciones, recibido_por)
            values (?,?,?,?,?)
            """, salidaId, r.cantidadDevuelta(), r.estadoObjeto(), r.observaciones(), r.recibidoPor().trim());

        boolean conIncidencia = false;
        int faltante = cantidad - r.cantidadDevuelta();

        if (faltante > 0) { // 10.3.2 objetos no recuperados
            jdbc.update("insert into incidencias (salida_id, tipo, cantidad, detalle) values (?,?,?,?)",
                salidaId, "NO_RECUPERADO", faltante, r.observaciones());
            conIncidencia = true;
        }
        if (r.cantidadDevuelta() > 0) {
            if ("DANADO".equals(r.estadoObjeto())) { // 10.3.1 devueltos en mal estado
                jdbc.update("insert into incidencias (salida_id, tipo, cantidad, detalle) values (?,?,?,?)",
                    salidaId, "DANADO", r.cantidadDevuelta(), r.observaciones());
                conIncidencia = true;
            } else {
                jdbc.update("update objetos set stock = stock + ? where id = ?", r.cantidadDevuelta(), objetoId);
            }
        }
        jdbc.update("""
            update salidas set fecha_retorno = now(), estado = ?,
                   comentarios = coalesce(comentarios,'') ||
                                 case when ? is null or ? = '' then '' else ' | Devolución: ' || ? end
            where id = ?
            """, conIncidencia ? "CON_INCIDENCIA" : "DEVUELTO",
            r.observaciones(), r.observaciones(), r.observaciones(), salidaId);
        return salida(salidaId);
    }

    // ---------- Registro de nuevos objetos ----------

    public Map<String, Object> crearObjeto(ObjetoRequest r) {
        try {
            Long id = jdbc.queryForObject(
                "insert into objetos (codigo, descripcion, stock) values (?,?,?) returning id",
                Long.class, r.codigo().trim().toUpperCase(), r.descripcion().trim(), r.stock());
            return jdbc.queryForMap("select id, codigo, descripcion, stock from objetos where id = ?", id);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un objeto con ese código");
        }
    }
}
