const express = require('express');
const cors = require('cors');
require('dotenv').config();
const path = require('path');
const adminCtrl = require('./controllers/adminController');

const authCtrl = require('./controllers/authController');
const choferCtrl = require('./controllers/choferController');
const clienteCtrl = require('./controllers/clienteController');
const { verificarToken } = require('./middlewares/auth');

const app = express();

// 1. Habilitar CORS para Web (localhost:8080) y móvil
app.use(
  cors({
    origin: '*',
   methods: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
    allowedHeaders: ['Content-Type', 'Authorization'],
  })
);

app.use(express.json());
app.use('/despacho', express.static(path.join(__dirname, '..', 'public')));

// 2. Middleware de roles compatible con Azure SQL ('Conductor', 'Cliente', 'Administrador')
function soloRol(...rolesPermitidos) {
  const permitidosNormalizados = rolesPermitidos.map((r) => r.toLowerCase());
  return (req, res, next) => {
    const rolUsuario = (req.usuario?.rol || '').toLowerCase();
    // Equivalencia entre 'Conductor' (Azure SQL) y 'chofer' (rutas previas)
    const rolNormalizado = rolUsuario === 'conductor' ? 'chofer' : rolUsuario;

    if (
      !rolUsuario ||
      (!permitidosNormalizados.includes(rolUsuario) &&
        !permitidosNormalizados.includes(rolNormalizado))
    ) {
      return res.status(403).json({ message: 'Acceso denegado por rol' });
    }
    next();
  };
}

// 3. Ruta de Autenticación (acepta /api/auth/login y /login)
app.post('/api/auth/login', authCtrl.login);
app.post('/login', authCtrl.login);
app.post('/api/auth/registro', authCtrl.registro);

// 4. Rutas Chofer / Conductor
const soloChofer = [verificarToken, soloRol('Conductor', 'chofer')];

app.get('/api/chofer/rol-salida', ...soloChofer, choferCtrl.obtenerRolSalida);
app.get('/api/chofer/servicio-activo', ...soloChofer, choferCtrl.obtenerServicioActivo);
app.get('/api/chofer/historial', ...soloChofer, choferCtrl.obtenerHistorial);
app.put('/api/chofer/servicio/:id/estado', ...soloChofer, choferCtrl.actualizarEstadoServicio);
app.patch('/api/chofer/servicio/:id/estado', ...soloChofer, choferCtrl.actualizarEstadoServicio);
app.post('/api/chofer/incidencia', ...soloChofer, choferCtrl.reportarIncidencia);
app.post('/api/chofer/ubicacion', ...soloChofer, choferCtrl.actualizarUbicacion);
app.post('/api/chofer/push-token', ...soloChofer, choferCtrl.guardarPushToken);

// 5. Rutas Cliente
app.post('/api/cliente/solicitar-taxi', verificarToken, soloRol('Cliente', 'cliente'), clienteCtrl.solicitarTaxi);
app.get('/api/cliente/solicitud-activa', verificarToken, soloRol('Cliente', 'cliente'), clienteCtrl.estadoSolicitudActiva);

// 6. Despacho (solo administrador)
const soloAdmin = [verificarToken, soloRol('Administrador')];
app.get('/api/admin/panel', ...soloAdmin, adminCtrl.panel);
app.post('/api/admin/asignar', ...soloAdmin, adminCtrl.asignar);
app.post('/api/admin/cancelar', ...soloAdmin, adminCtrl.cancelar);
app.post('/api/admin/disponible', ...soloAdmin, adminCtrl.ponerDisponible);

const PORT = process.env.PORT || 3000;
app.listen(PORT, '0.0.0.0', () => console.log(`API Radio Taxi Base 50 corriendo en puerto ${PORT}`));
