const { sql, getPool } = require('../config/db');
const { ponerEnFila, despachar } = require('../services/despacho');

const idUsuarioDe = (req) =>
  req.usuario?.id ?? req.usuario?.IdUsuario ?? req.usuario?.idUsuario;

const estadoApp = (e) => {
  const mapa = {
    Pendiente: 'pendiente',
    Asignado: 'asignado',
    EnCamino: 'en_camino',
    Completado: 'completado',
    Cancelado: 'cancelado',
    Reasignado: 'reasignado',
    Disponible: 'disponible',
    EnServicio: 'en_servicio',
    Ausente: 'ausente',
    Averiado: 'averiado',
  };
  return mapa[e] || e;
};

async function buscarConductor(pool, idUsuario) {
  const r = await pool.request()
    .input('idUsuario', sql.Int, idUsuario)
    .query(
      `SELECT TOP 1 IdConductor, IdAutomovil, Estado
       FROM Conductores WHERE IdUsuario = @idUsuario AND Activo = 1`
    );
  return r.recordset[0] || null;
}

exports.obtenerRolSalida = async (req, res) => {
  try {
    const pool = await getPool();
    let cond = await buscarConductor(pool, idUsuarioDe(req));
    if (!cond) return res.status(404).json({ mensaje: 'Unidad no asignada al conductor.' });

    // Disponible + app abierta = llegó a la base
    if (cond.Estado === 'Disponible') {
      try {
        await ponerEnFila(pool, cond.IdConductor);
        await despachar(pool); // por si había servicios esperando
      } catch (e) {
        console.error('Fila/despacho:', e.message);
      }
      cond = await buscarConductor(pool, idUsuarioDe(req)); // el estado pudo cambiar
    }

    const r = await pool.request()
      .input('idConductor', sql.Int, cond.IdConductor)
      .query(
        `SELECT TOP 1
           a.NumeroUnidad AS numero_economico,
           (SELECT COUNT(*) FROM RolSalida r2
             WHERE r2.IdTurno = rs.IdTurno AND r2.HoraSalida IS NULL
               AND r2.Posicion <= rs.Posicion) AS posicion_rol
         FROM Conductores c
         LEFT JOIN Automoviles a ON a.IdAutomovil = c.IdAutomovil
         LEFT JOIN RolSalida rs ON rs.IdConductor = c.IdConductor
              AND rs.HoraSalida IS NULL
              AND rs.IdTurno IN (SELECT IdTurno FROM Turnos WHERE FechaCierre IS NULL)
         WHERE c.IdConductor = @idConductor
         ORDER BY rs.HoraLlegada DESC`
      );

    const fila = r.recordset[0] || {};
    res.json({
      numero_economico: fila.numero_economico ?? null,
      posicion_rol: fila.posicion_rol || null,
      estado: estadoApp(cond.Estado),
    });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al consultar el rol', detalle: error.message });
  }
};

exports.obtenerServicioActivo = async (req, res) => {
  try {
    const pool = await getPool();
    const cond = await buscarConductor(pool, idUsuarioDe(req));
    if (!cond) return res.json(null);

    const r = await pool.request()
      .input('idConductor', sql.Int, cond.IdConductor)
      .query(
        `SELECT TOP 1
           IdServicio       AS id,
           Direccion        AS direccion,
           Referencia       AS referencia,
           TelefonoContacto AS telefono_cliente,
           Estado           AS estado,
           FechaCreacion    AS fecha_hora
         FROM Servicios
         WHERE IdConductor = @idConductor AND Estado IN ('Asignado', 'EnCamino')
         ORDER BY FechaCreacion DESC`
      );

    const fila = r.recordset[0];
    if (!fila) return res.json(null);
    res.json({ ...fila, estado: estadoApp(fila.estado) });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al consultar servicio', detalle: error.message });
  }
};

exports.actualizarEstadoServicio = async (req, res) => {
  const { id } = req.params;
  const { estado } = req.body;

  const mapa = { en_camino: 'EnCamino', completado: 'Completado' };
  const nuevoEstado = mapa[estado];
  if (!nuevoEstado) return res.status(400).json({ mensaje: 'Estado no válido' });

  try {
    const pool = await getPool();
    const cond = await buscarConductor(pool, idUsuarioDe(req));
    if (!cond) return res.status(404).json({ mensaje: 'Conductor no encontrado.' });

    const r = await pool.request()
      .input('id', sql.Int, parseInt(id, 10))
      .input('idConductor', sql.Int, cond.IdConductor)
      .input('estado', sql.NVarChar, nuevoEstado)
      .query(
        `UPDATE Servicios
         SET Estado = @estado,
             FechaCompletado = CASE WHEN @estado = 'Completado' THEN GETDATE() ELSE FechaCompletado END
         WHERE IdServicio = @id AND IdConductor = @idConductor`
      );

    if (r.rowsAffected[0] === 0) {
      return res.status(404).json({ mensaje: 'Servicio no encontrado o fue reasignado/cancelado.' });
    }

    if (nuevoEstado === 'Completado') {
      await pool.request()
        .input('idConductor', sql.Int, cond.IdConductor)
        .query("UPDATE Conductores SET Estado = 'Disponible' WHERE IdConductor = @idConductor");
    }

    res.json({ mensaje: `Servicio marcado como ${estado}` });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al actualizar servicio', detalle: error.message });
  }
};

exports.reportarIncidencia = async (req, res) => {
  const { tipo, descripcion } = req.body;

  // Tipos permitidos por el CHECK: Averia, Ausencia, Otro
  const t = String(tipo || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const tipos = { averia: 'Averia', ausencia: 'Ausencia', otro: 'Otro' };
  const tipoDb = tipos[t];
  if (!tipoDb) return res.status(400).json({ mensaje: 'Tipo de incidencia no válido' });

  try {
    const pool = await getPool();
    const cond = await buscarConductor(pool, idUsuarioDe(req));
    if (!cond) return res.status(404).json({ mensaje: 'Conductor no encontrado.' });

    await pool.request()
      .input('idConductor', sql.Int, cond.IdConductor)
      .input('tipo', sql.NVarChar, tipoDb)
      .input('descripcion', sql.NVarChar, descripcion || null)
      .query(
        `INSERT INTO Incidencias (IdConductor, Tipo, Descripcion, Fecha, Atendida)
         VALUES (@idConductor, @tipo, @descripcion, GETDATE(), 0)`
      );

    const nuevoEstadoConductor = { Averia: 'Averiado', Ausencia: 'Ausente' }[tipoDb];
    if (nuevoEstadoConductor) {
      await pool.request()
        .input('idConductor', sql.Int, cond.IdConductor)
        .input('estado', sql.NVarChar, nuevoEstadoConductor)
        .query('UPDATE Conductores SET Estado = @estado WHERE IdConductor = @idConductor');
              await pool.request()
        .input('idConductor', sql.Int, cond.IdConductor)
        .query('UPDATE RolSalida SET HoraSalida = GETDATE() WHERE IdConductor = @idConductor AND HoraSalida IS NULL');
    }

    res.json({ mensaje: 'Incidencia registrada correctamente' });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al registrar incidencia', detalle: error.message });
  }
};

exports.obtenerHistorial = async (req, res) => {
  try {
    const pool = await getPool();
    const cond = await buscarConductor(pool, idUsuarioDe(req));
    if (!cond) return res.json([]);

    const r = await pool.request()
      .input('idConductor', sql.Int, cond.IdConductor)
      .query(
        `SELECT TOP 15
           IdServicio    AS id,
           Direccion     AS direccion,
           Referencia    AS referencia,
           Estado        AS estado,
           FechaCreacion AS fecha_hora
         FROM Servicios
         WHERE IdConductor = @idConductor
         ORDER BY FechaCreacion DESC`
      );

    res.json(r.recordset.map((f) => ({ ...f, estado: estadoApp(f.estado) })));
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al obtener historial', detalle: error.message });
  }
};
exports.actualizarUbicacion = async (req, res) => {
  const lat = parseFloat(req.body.lat ?? req.body.latitud);
  const lng = parseFloat(req.body.lng ?? req.body.longitud);

  if (Number.isNaN(lat) || Number.isNaN(lng)) {
    return res.status(400).json({ mensaje: 'Latitud y longitud son obligatorias.' });
  }

  try {
    const pool = await getPool();
    const cond = await buscarConductor(pool, idUsuarioDe(req));
    if (!cond || !cond.IdAutomovil) {
      return res.status(404).json({ mensaje: 'Conductor sin unidad asignada.' });
    }

    await pool.request()
      .input('idAutomovil', sql.Int, cond.IdAutomovil)
      .input('lat', sql.Float, lat)
      .input('lng', sql.Float, lng)
      .query(
        `UPDATE Automoviles
         SET Latitud = @lat, Longitud = @lng, UltimaUbicacion = GETDATE()
         WHERE IdAutomovil = @idAutomovil`
      );

    res.json({ mensaje: 'Ubicación actualizada' });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al actualizar ubicación', detalle: error.message });
  }
};

exports.guardarPushToken = async (req, res) => {
  const token = req.body.fcm_token ?? req.body.token;
  //if (!token) return res.status(400).json({ mensaje: 'Token requerido.' });
  if (!token) return res.status(400).json({ mensaje: 'Token requerido.' });


  try {
    const pool = await getPool();
    await pool.request()
      .input('idUsuario', sql.Int, idUsuarioDe(req))
      .input('token', sql.NVarChar, String(token))
      .query('UPDATE Usuarios SET FcmToken = @token WHERE IdUsuario = @idUsuario');

    res.json({ mensaje: 'Token registrado' });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al guardar token', detalle: error.message });
  }
};