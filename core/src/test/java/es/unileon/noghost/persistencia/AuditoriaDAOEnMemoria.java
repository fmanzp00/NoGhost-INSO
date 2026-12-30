package es.unileon.noghost.persistencia;

import es.unileon.noghost.usuarios.RegistroAuditoria;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** AuditoriaDAO falso para los tests: guarda los registros en una lista, sin base de datos. */
public class AuditoriaDAOEnMemoria extends AuditoriaDAO {

    /** Lo que se ha guardado, en orden. */
    public final List<RegistroAuditoria> registros = new ArrayList<>();

    @Override
    public long insertar(RegistroAuditoria registro) {
        long id = registros.size() + 1L;
        registros.add(registro.conId(id));
        return id;
    }

    @Override
    public Optional<RegistroAuditoria> buscarPorId(long id) {
        return registros.stream().filter(r -> r.id() == id).findFirst();
    }

    /** El último registro guardado. */
    public RegistroAuditoria ultimo() {
        return registros.get(registros.size() - 1);
    }
}
