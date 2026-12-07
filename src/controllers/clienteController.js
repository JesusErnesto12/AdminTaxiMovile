const { sql, getPool } = require('../config/db');
const { despachar } = require('../services/despacho');

const idUsuarioDe = (req) =>
  req.usuario?.id ?? req.usuario?.IdUsuario ?? req.usuario?.idUsuario;

// La app espera estados en minúscula con guion bajo (como antes)
const estadoApp = (e) => {
  const mapa = {
    Pendiente: 'pendiente',
    Asignado: 'asignado',
    EnCamino: 'en_camino',
    Completado: 'completado',
    Cancelado: 'cancelado',
    Reasignado: 'reasignado',
  };
  return mapa[e] || e;
};

exports.solicitarTaxi = async (req, res) => {
  const { direccion, referencia, telefono } = req.body;

  if (!direccion || !String(direccion).trim()) {
    return res.status(400).json({ mensaje: 'La dirección es obligatoria.' });
  }

  try {
    const pool = await getPool();
    const idUsuario = idUsuarioDe(req);

    // Cliente ligado al usuario (puede no existir; IdCliente acepta NULL)
    const cli = await pool.request()
      .input('idUsuario', sql.Int, idUsuario)
      .query('SELECT TOP 1 IdCliente FROM Clientes WHERE IdUsuario = @idUsuario');
    const idCliente = cli.recordset[0]?.IdCliente ?? null;

    // Turno abierto (no se crea ninguno por cuenta propia)
    const turno = await pool.request().query(
      `SELECT TOP 1 IdTurno FROM Turnos
       WHERE FechaCierre IS NULL
       ORDER BY FechaInicio DESC`
    );
    if (turno.recordset.length === 0) {
      return res.status(409).json({
        mensaje: 'La base no tiene un turno abierto. Intenta más tarde.',
      });
    }
    const idTurno = turno.recordset[0].IdTurno;

    const result = await pool.request()
      .input('idTurno', sql.Int, idTurno)
      .input('idCliente', sql.Int, idCliente)
      .input('direccion', sql.NVarChar, String(direccion).trim())
      .input('referencia', sql.NVarChar, referencia || null)
      .input('telefono', sql.NVarChar, telefono || null)
      .query(
        `INSERT INTO Servicios
           (IdTurno, IdCliente, Origen, Direccion, Referencia, TelefonoContacto, Estado, FechaCreacion)
         OUTPUT INSERTED.IdServicio
         VALUES
           (@idTurno, @idCliente, 'AppCliente', @direccion, @referencia, @telefono, 'Pendiente', GETDATE())`
      );

    const idServicio = result.recordset[0].IdServicio;

    let asignado = null;
    try {
      asignado = await despachar(pool);
    } catch (e) {
      console.error('Despacho:', e.message); // la solicitud ya quedó guardada
    }

    res.status(201).json({
      id: idServicio,
      mensaje: asignado
        ? 'Unidad asignada. Tu taxi va en camino.'
        : 'Solicitud enviada a la base. Esperando asignación de unidad.',
    });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al solicitar taxi', detalle: error.message });
  }
};

exports.estadoSolicitudActiva = async (req, res) => {
  try {
    const pool = await getPool();
    const result = await pool.request()
      .input('idUsuario', sql.Int, idUsuarioDe(req))
      .query(
        `SELECT TOP 1
           s.IdServicio AS id,
           s.Direccion  AS direccion,
           s.Referencia AS referencia,
           s.Estado     AS estado,
           a.NumeroUnidad AS numero_economico,
           c.Nombre     AS nombre_chofer
         FROM Servicios s
         INNER JOIN Clientes cl ON cl.IdCliente = s.IdCliente
         LEFT JOIN Conductores c ON c.IdConductor = s.IdConductor
         LEFT JOIN Automoviles a ON a.IdAutomovil = COALESCE(s.IdAutomovil, c.IdAutomovil)
         WHERE cl.IdUsuario = @idUsuario
           AND s.Estado IN ('Pendiente', 'Asignado', 'EnCamino')
         ORDER BY s.FechaCreacion DESC`
      );

    const fila = result.recordset[0];
    if (!fila) return res.json(null);
    res.json({ ...fila, estado: estadoApp(fila.estado) });
  } catch (error) {
    res.status(500).json({ mensaje: 'Error al consultar estado', detalle: error.message });
  }
};