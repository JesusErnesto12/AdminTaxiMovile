const { sql } = require('../config/db');

// Mete al conductor al final de la fila del turno abierto (si no está ya)
async function ponerEnFila(pool, idConductor) {
  await pool.request()
    .input('idConductor', sql.Int, idConductor)
    .query(`
      IF EXISTS (SELECT 1 FROM Turnos WHERE FechaCierre IS NULL)
         AND NOT EXISTS (
           SELECT 1 FROM RolSalida rs
           JOIN Turnos t ON t.IdTurno = rs.IdTurno AND t.FechaCierre IS NULL
           WHERE rs.IdConductor = @idConductor AND rs.HoraSalida IS NULL)
      INSERT INTO RolSalida (IdTurno, IdConductor, Posicion, HoraLlegada)
      SELECT TOP 1 t.IdTurno, @idConductor,
             ISNULL((SELECT MAX(Posicion) FROM RolSalida WITH (UPDLOCK, HOLDLOCK)
                     WHERE IdTurno = t.IdTurno), 0) + 1,
             GETDATE()
      FROM Turnos t
      WHERE t.FechaCierre IS NULL
      ORDER BY t.FechaInicio DESC
    `);
}

// Asigna el servicio pendiente más antiguo al primero de la fila.
// Devuelve { idServicio, idConductor } o null si no había con quién.
async function despachar(pool) {
  const tx = new sql.Transaction(pool);
  await tx.begin();
  try {
    const s = await new sql.Request(tx).query(`
      SELECT TOP 1 s.IdServicio
      FROM Servicios s WITH (UPDLOCK, ROWLOCK, READPAST)
      JOIN Turnos t ON t.IdTurno = s.IdTurno AND t.FechaCierre IS NULL
      WHERE s.Estado = 'Pendiente' AND s.IdConductor IS NULL AND s.Origen = 'AppCliente'
      ORDER BY s.FechaCreacion ASC`);
    if (s.recordset.length === 0) { await tx.rollback(); return null; }

    const c = await new sql.Request(tx).query(`
      SELECT TOP 1 rs.IdRolSalida, rs.IdConductor, cd.IdAutomovil
      FROM RolSalida rs WITH (UPDLOCK, ROWLOCK, READPAST)
      JOIN Conductores cd ON cd.IdConductor = rs.IdConductor
      JOIN Turnos t ON t.IdTurno = rs.IdTurno AND t.FechaCierre IS NULL
      WHERE rs.HoraSalida IS NULL AND cd.Estado = 'Disponible' AND cd.Activo = 1
      ORDER BY rs.Posicion ASC`);
    if (c.recordset.length === 0) { await tx.rollback(); return null; }

    const { IdServicio } = s.recordset[0];
    const { IdRolSalida, IdConductor, IdAutomovil } = c.recordset[0];

    await new sql.Request(tx)
      .input('idServicio', sql.Int, IdServicio)
      .input('idConductor', sql.Int, IdConductor)
      .input('idAutomovil', sql.Int, IdAutomovil)
      .input('idRol', sql.Int, IdRolSalida)
      .query(`
        UPDATE Servicios
           SET IdConductor = @idConductor, IdAutomovil = @idAutomovil,
               Estado = 'Asignado', FechaAsignacion = GETDATE()
         WHERE IdServicio = @idServicio AND Estado = 'Pendiente';
        UPDATE RolSalida SET HoraSalida = GETDATE() WHERE IdRolSalida = @idRol;
        UPDATE Conductores SET Estado = 'EnServicio' WHERE IdConductor = @idConductor;
      `);

    await tx.commit();
    return { idServicio: IdServicio, idConductor: IdConductor };
  } catch (err) {
    try { await tx.rollback(); } catch (_) {}
    throw err;
  }
}

module.exports = { ponerEnFila, despachar };