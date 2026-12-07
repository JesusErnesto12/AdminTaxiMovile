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
      token,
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
      token,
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
    rol, // 'Conductor' o 'Cliente'
    nombreUsuario,
    correo,
    password,
    telefono,
    // Campos exclusivos de Conductor (Chofer)
    numeroLicencia,
    numeroEconomico,
    placas,
    modeloVehiculo,
    // Campos exclusivos de Cliente
    direccionHabitual,
  } = req.body;

  if (!rol || !nombreUsuario || !correo || !password) {
    return res.status(400).json({ message: 'Faltan datos obligatorios de la cuenta' });
  }

  const rolNormalizado = rol.toLowerCase() === 'chofer' || rol.toLowerCase() === 'conductor'
    ? 'Conductor'
    : 'Cliente';

  const pool = await getPool();
  const transaction = new sql.Transaction(pool);

  try {
    await transaction.begin();

    // 1. Verificar duplicados
    const checkUser = await new sql.Request(transaction)
      .input('correo', sql.NVarChar(150), correo.trim())
      .input('nombre', sql.NVarChar(100), nombreUsuario.trim())
      .query(`SELECT IdUsuario FROM dbo.Usuarios WHERE Correo = @correo OR NombreUsuario = @nombre`);

    if (checkUser.recordset.length > 0) {
      await transaction.rollback();
      return res.status(409).json({ message: 'El usuario o correo ya está registrado' });
    }

    // 2. Insertar en dbo.Usuarios
    const hash = await bcrypt.hash(password, 10);
    const insertUser = await new sql.Request(transaction)
      .input('nombre', sql.NVarChar(100), nombreUsuario.trim())
      .input('correo', sql.NVarChar(150), correo.trim())
      .input('hash', sql.NVarChar(255), hash)
      .input('rol', sql.NVarChar(50), rolNormalizado)
      .query(`
        INSERT INTO dbo.Usuarios (NombreUsuario, Correo, PasswordHash, Rol, Activo)
        OUTPUT INSERTED.IdUsuario
        VALUES (@nombre, @correo, @hash, @rol, 1)
      `);

    const nuevoIdUsuario = insertUser.recordset[0].IdUsuario;

    // 3. Guardar perfil diferenciado según el rol elegido
    if (rolNormalizado === 'Conductor') {
      if (!numeroLicencia || !numeroEconomico || !placas) {
        await transaction.rollback();
        return res.status(400).json({ message: 'Licencia, número económico y placas son obligatorios para Chofer' });
      }
      await new sql.Request(transaction)
        .input('idUsuario', sql.Int, nuevoIdUsuario)
        .input('telefono', sql.NVarChar(20), telefono || '')
        .input('licencia', sql.NVarChar(50), numeroLicencia.trim())
        .input('economico', sql.NVarChar(20), numeroEconomico.trim())
        .input('placas', sql.NVarChar(20), placas.trim())
        .input('modelo', sql.NVarChar(100), modeloVehiculo || '')
        .query(`
          INSERT INTO dbo.Conductores (IdUsuario, Telefono, NumeroLicencia, NumeroEconomico, Placas, ModeloVehiculo)
          VALUES (@idUsuario, @telefono, @licencia, @economico, @placas, @modelo)
        `);
    } else {
      await new sql.Request(transaction)
        .input('idUsuario', sql.Int, nuevoIdUsuario)
        .input('telefono', sql.NVarChar(20), telefono || '')
        .input('direccion', sql.NVarChar(255), direccionHabitual || '')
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
      token,
      usuario: {
        id: nuevoIdUsuario,
        nombre: nombreUsuario.trim(),
        correo: correo.trim(),
        rol: rolNormalizado,
      },
    });
  } catch (error) {
    if (transaction._aborted === false) {
      await transaction.rollback();
    }
    console.error('Error en registro:', error);
    return res.status(500).json({ message: 'Error al registrar cuenta en Azure SQL' });
  }
};

module.exports = { login, registro };


module.exports = { login, registro };
