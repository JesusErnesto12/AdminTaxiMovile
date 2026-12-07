const { sql, getPool } = require('../config/db');

exports.panel = async (req, res) => {
  try {
    const pool = await getPool();
    const pend = await pool.request().query(
      `SELECT s.IdServicio, s.Direccion, s.Referencia, s.TelefonoContacto, s.FechaCreacion,
              ISNULL(cl.Nombre, 'Sin cliente') AS Cliente
       FROM Servicios s
       JOIN Turnos t ON t.IdTurno = s.IdTurno AND t.FechaCierre IS NULL
       LEFT JOIN Clientes cl ON cl.IdCliente = s.IdCliente
       WHERE s.Estado = 'Pendiente' AND s.IdConductor IS NULL
       ORDER BY s.FechaCreacion`
    );
    const cond = await pool.request().query(
      `SELECT c.IdConductor, c.Nombre, c.Estado, a.NumeroUnidad,
              (SELECT TOP 1 rs.Posicion FROM RolSalida rs
                 JOIN Turnos t ON t.IdTurno = rs.IdTurno AND t.FechaCierre IS NULL
                WHERE rs.IdConductor = c.IdConductor AND rs.HoraSalida IS NULL) AS Fila
       FROM Conductores c
       LEFT JOIN Automoviles a ON a.IdAutomovil = c.IdAutomovil
       WHERE c.Activo = 1
       ORDER BY CASE WHEN c.Estado = 'Disponible' THEN 0 ELSE 1 END, c.Nombre`
    );
    res.json({ pendientes: pend.recordset, conductores: cond.recordset });
  } catch (e) {
    res.status(500).json({ mensaje: 'Error en panel', detalle: e.message });
  }
};

exports.asignar = async (req, res) => {
  const idServicio = parseInt(req.body.idServicio, 10);
  const idConductor = parseInt(req.body.idConductor, 10);
  if (!idServicio || !idConductor) return res.status(400).json({ mensaje: 'Datos incompletos.' });

  try {
    const pool = await getPool();
    const tx = new sql.Transaction(pool);
    await tx.begin();
    try {
      const c = await new sql.Request(tx)
        .input('idConductor', sql.Int, idConductor)
        .query('SELECT IdAutomovil, Estado FROM Conductores WHERE IdConductor = @idConductor AND Activo = 1');
      if (!c.recordset[0]) { await tx.rollback(); return res.status(404).json({ mensaje: 'Conductor no encontrado.' }); }
      if (c.recordset[0].Estado !== 'Disponible') {
        await tx.rollback();
        return res.status(409).json({ mensaje: 'El conductor no está disponible.' });
      }

      const u = await new sql.Request(tx)
        .input('idServicio', sql.Int, idServicio)
        .input('idConductor', sql.Int, idConductor)
        .input('idAutomovil', sql.Int, c.recordset[0].IdAutomovil)
        .query(
          `UPDATE Servicios
              SET IdConductor = @idConductor, IdAutomovil = @idAutomovil,
                  Estado = 'Asignado', FechaAsignacion = GETDATE(),
                  IdUsuarioDespacha = ${parseInt(req.usuario.id, 10) || 'NULL'}
            WHERE IdServicio = @idServicio AND Estado = 'Pendiente'`
        );
      if (u.rowsAffected[0] === 0) {
        await tx.rollback();
        return res.status(409).json({ mensaje: 'El servicio ya no está pendiente.' });
      }

      await new sql.Request(tx)
        .input('idConductor', sql.Int, idConductor)
        .query(`UPDATE RolSalida SET HoraSalida = GETDATE() WHERE IdConductor = @idConductor AND HoraSalida IS NULL;
                UPDATE Conductores SET Estado = 'EnServicio' WHERE IdConductor = @idConductor;`);

      await tx.commit();
      res.json({ mensaje: 'Servicio asignado.' });
    } catch (e) {
      try { await tx.rollback(); } catch (_) {}
      throw e;
    }
  } catch (e) {
    res.status(500).json({ mensaje: 'Error al asignar', detalle: e.message });
  }
};

exports.cancelar = async (req, res) => {
  try {
    const pool = await getPool();
    const r = await pool.request()
      .input('id', sql.Int, parseInt(req.body.idServicio, 10))
      .query("UPDATE Servicios SET Estado = 'Cancelado' WHERE IdServicio = @id AND Estado = 'Pendiente'");
    if (r.rowsAffected[0] === 0) return res.status(409).json({ mensaje: 'El servicio ya no está pendiente.' });
    res.json({ mensaje: 'Servicio cancelado.' });
  } catch (e) {
    res.status(500).json({ mensaje: 'Error al cancelar', detalle: e.message });
  }
};

exports.ponerDisponible = async (req, res) => {
  try {
    const pool = await getPool();
    await pool.request()
      .input('id', sql.Int, parseInt(req.body.idConductor, 10))
      .query("UPDATE Conductores SET Estado = 'Disponible' WHERE IdConductor = @id AND Estado IN ('Ausente','Averiado')");
    res.json({ mensaje: 'Conductor disponible.' });
  } catch (e) {
    res.status(500).json({ mensaje: 'Error', detalle: e.message });
  }
};