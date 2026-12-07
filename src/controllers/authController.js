const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { sql, getPool } = require('../config/db');

const login = async (req, res) => {
  try {
    const identificador = req.body.correo || req.body.usuario || req.body.nombreUsuario;
    const { password } = req.body;

    if (!identificador || !password) {
      return res.status(400).json({ message: 'Usuario/correo y contraseña requeridos', mensaje: 'Usuario/correo y contraseña requeridos' });
    }

    const pool = await getPool();
    const result = await pool
      .request()
      .input('identificador', sql.NVarChar(150), identificador.trim())
      .query(`
        SELECT IdUsuario, NombreUsuario, Correo, PasswordHash, Rol, Activo
        FROM dbo.Usuarios
        WHERE (Correo = @identificador OR NombreUsuario = @identificador)
          AND Activo = 1
      `);

    const usuario = result.recordset[0];

    if (!usuario || !usuario.PasswordHash) {
      return res.status(401).json({ message: 'Credenciales inválidas', mensaje: 'Credenciales inválidas' });
    }

    const passwordValido = await bcrypt.compare(password, usuario.PasswordHash);

    if (!passwordValido) {
      return res.status(401).json({ message: 'Credenciales inválidas' });
    }

    const rolDB = usuario.Rol;

    const token = jwt.sign(
      { id: usuario.IdUsuario, rol: rolDB },
      process.env.JWT_SECRET || 'secreto_temporal',
      { expiresIn: '8h' }
    );

return res.json({
  message: 'Login exitoso',
  mensaje: 'Login exitoso',
  token,
  id: usuario.IdUsuario,
  nombre: usuario.NombreUsuario,
  correo: usuario.Correo,
  rol: rolDB,
  usuario: {
    id: usuario.IdUsuario,
    nombre: usuario.NombreUsuario,
    correo: usuario.Correo,
    rol: rolDB,
  },
}); 
  } catch (error) {
    console.error('Error en login:', error);
    return res.status(500).json({ message: 'Error interno del servidor', mensaje: 'Error interno del servidor' });
  }
};

const registro = async (req, res) => {
  const {
    rol,
    nombreUsuario,
    correo,
    password,
    telefono,
    numeroEconomico,
    placas,
    modeloVehiculo,
    direccionHabitual,
  } = req.body;

  if (!rol || !nombreUsuario || !correo || !password) {
    return res.status(400).json({ message: 'Faltan datos obligatorios de la cuenta' });
  }

  const rolNormalizado = ['chofer', 'conductor'].includes(rol.toLowerCase())
    ? 'Conductor'
    : 'Cliente';

  let transaction;

  try {
    const pool = await getPool();
    transaction = new sql.Transaction(pool);
    await transaction.begin();

    const checkUser = await new sql.Request(transaction)
      .input('correo', sql.NVarChar(150), correo.trim())
      .input('nombre', sql.NVarChar(50), nombreUsuario.trim())
      .query(`SELECT IdUsuario FROM dbo.Usuarios WHERE Correo = @correo OR NombreUsuario = @nombre`);

    if (checkUser.recordset.length > 0) {
      await transaction.rollback();
      return res.status(409).json({ message: 'El usuario o correo ya está registrado' });
    }

    if (rolNormalizado === 'Conductor' && (!numeroEconomico || !placas)) {
      await transaction.rollback();
      return res.status(400).json({ message: 'Número económico y placas son obligatorios para Chofer' });
    }

    const hash = await bcrypt.hash(password, 10);
    const insertUser = await new sql.Request(transaction)
      .input('nombre', sql.NVarChar(50), nombreUsuario.trim())
      .input('correo', sql.NVarChar(150), correo.trim())
      .input('hash', sql.NVarChar(255), hash)
      .input('rol', sql.NVarChar(20), rolNormalizado)
      .query(`
        INSERT INTO dbo.Usuarios (NombreUsuario, Correo, PasswordHash, Rol, Activo, IntentosFallidos, FechaCreacion)
        OUTPUT INSERTED.IdUsuario
        VALUES (@nombre, @correo, @hash, @rol, 1, 0, SYSDATETIME())
      `);

    const nuevoIdUsuario = insertUser.recordset[0].IdUsuario;

    if (rolNormalizado === 'Conductor') {
      const insertAuto = await new sql.Request(transaction)
        .input('unidad', sql.NVarChar(10), numeroEconomico.trim())
        .input('placas', sql.NVarChar(15), placas.trim())
        .input('modelo', sql.NVarChar(50), modeloVehiculo || null)
        .query(`
          INSERT INTO dbo.Automoviles (NumeroUnidad, Placas, Modelo, Activo)
          OUTPUT INSERTED.IdAutomovil
          VALUES (@unidad, @placas, @modelo, 1)
        `);

      const idAutomovil = insertAuto.recordset[0].IdAutomovil;

      await new sql.Request(transaction)
        .input('idUsuario', sql.Int, nuevoIdUsuario)
        .input('idAutomovil', sql.Int, idAutomovil)
        .input('nombre', sql.NVarChar(100), nombreUsuario.trim())
        .input('telefono', sql.NVarChar(20), telefono || '')
        .query(`
          INSERT INTO dbo.Conductores (IdUsuario, IdAutomovil, Nombre, Telefono, Estado, Activo, FechaAlta)
          VALUES (@idUsuario, @idAutomovil, @nombre, @telefono, 'Disponible', 1, SYSDATETIME())
        `);
    } else {
      await new sql.Request(transaction)
        .input('idUsuario', sql.Int, nuevoIdUsuario)
        .input('nombre', sql.NVarChar(100), nombreUsuario.trim())
        .input('telefono', sql.NVarChar(20), telefono || '')
        .input('direccion', sql.NVarChar(200), direccionHabitual || '')
        .query(`
          INSERT INTO dbo.Clientes (IdUsuario, Nombre, Telefono, Direccion, EsFrecuente, FechaAlta)
          VALUES (@idUsuario, @nombre, @telefono, @direccion, 0, SYSDATETIME())
        `);
    }

    await transaction.commit();

    const token = jwt.sign(
      { id: nuevoIdUsuario, rol: rolNormalizado },
      process.env.JWT_SECRET || 'secreto_temporal',
      { expiresIn: '8h' }
    );

return res.status(201).json({
  message: `Cuenta de ${rolNormalizado} creada exitosamente`,
  mensaje: `Cuenta de ${rolNormalizado} creada exitosamente`,
  token,
  id: nuevoIdUsuario,
  nombre: nombreUsuario.trim(),
  correo: correo.trim(),
  rol: rolNormalizado,
  usuario: {
    id: nuevoIdUsuario,
    nombre: nombreUsuario.trim(),
    correo: correo.trim(),
    rol: rolNormalizado,
  },
});
  } catch (error) {
    try { if (transaction) await transaction.rollback(); } catch (_) {}
    console.error('Error en registro:', error);
    return res.status(500).json({
      message: 'Error al registrar cuenta en Azure SQL',
      detalle: error.message,
    });
  }
};

module.exports = { login, registro };