// Pruebas de firestore.rules contra el emulador local (nunca contra el Firebase real).
// Uso: ver firestore-tests/README.md
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { setLogLevel, doc, collection, setDoc, updateDoc, deleteDoc, getDoc, getDocs, getCountFromServer, query, where, writeBatch, serverTimestamp, Timestamp, deleteField } from 'firebase/firestore';

setLogLevel('silent');
const env = await initializeTestEnvironment({
  projectId: 'demo-marcaya',
  firestore: { host: '127.0.0.1', port: 8085, rules: readFileSync(process.argv[2] ?? '../firestore.rules', 'utf8') }
});
const correo = u => `${u}@prueba.test`;
const como = (u, email = correo(u)) => env.authenticatedContext(u, { email }).firestore();
const MIN = 60_000;
const lima = (ms = Date.now()) => new Date(ms - 300 * MIN).toISOString().slice(0, 10);
const hoy = lima(), mes = hoy.slice(0, 7);
const H = { entrada: '08:00', inicioDescanso: '13:00', finDescanso: '14:00', salida: '17:00', toleranciaMin: 5, diasLaborables: [1, 2, 3, 4, 5, 6], turnos: {} };
const G = { nombre: 'Oficina', latitud: -12.046374, longitud: -77.042793, radioMetros: 100 };
const CFG = { modo: 'SIMPLE', tarifaPorHora: 12, sueldoBase: 0, regimen: 'GENERAL', cargo: '' };
const COD = 'ADM-1234-A', COD2 = 'ADM-5678-KXWTR';

const empresa = (codigo, extra = {}) => ({ nombreComercial: 'Bodega', codigoAdministrador: codigo, plan: 'FREE', fechaCreacion: serverTimestamp(), moneda: 'PEN', modoPagoGlobal: 'SIMPLE', geocerca: G, horarioPredeterminado: H, sshhHabilitado: true, ...extra });
const alta = (u, admin, codigo, extra = {}) => ({ rol: 'COLABORADOR', adminId: admin, codigoVinculo: codigo, nombre: 'Ana', correo: correo(u), dni: '12345678', tipoDocumento: 'DNI', telefono: '987654321', activo: true, horaIngresoEsperada: '08:00', horario: H, creado: serverTimestamp(), ...extra });
const altaAdmin = (u, extra = {}) => ({ rol: 'ADMINISTRADOR', adminId: u, nombre: 'Jefe', correo: correo(u), activo: true, creado: serverTimestamp(), ...extra });
const marca = (u, admin, tipo, extra = {}) => ({ colaboradorId: u, colaboradorNombre: 'Ana', adminId: admin, tipo, timestamp: serverTimestamp(), fecha: hoy, mes, latitud: -12.0464, longitud: -77.0428, distanciaMetros: 3.2, dentroGeocerca: true, validacionFacial: ['INGRESO', 'FIN_DESCANSO'].includes(tipo), ...extra });
const marcar = (db, u, admin, tipo, extra) => { const b = writeBatch(db); b.set(doc(collection(db, 'marcajes')), marca(u, admin, tipo, extra)); b.update(doc(db, 'usuarios', u), { ultimoMarcaje: serverTimestamp() }); return b.commit(); };
const just = (u, admin, extra = {}) => ({ colaboradorId: u, colaboradorNombre: 'Ana', adminId: admin, motivo: 'CITA_MEDICA', detalle: 'Cita en la posta', fecha: hoy, estado: 'PENDIENTE', incidencia: 'TARDANZA', creado: serverTimestamp(), ...extra });
const alerta = (u, admin, extra = {}) => ({ colaboradorId: u, colaboradorNombre: 'Ana', adminId: admin, tipo: 'FUERA_RANGO', detalle: 'Ingreso a 300 m', fecha: hoy, creado: serverTimestamp(), ...extra });
const desc = (extra = {}) => ({ colaboradorId: 'col', colaboradorNombre: 'Ana', adminId: 'adm', concepto: 'Adelanto', motivo: 'x', monto: 20, fecha: hoy, mes, aplicadoPor: 'adm', creado: serverTimestamp(), ...extra });
const pago = (extra = {}) => ({ adminId: 'adm', colaboradorId: 'col', colaboradorNombre: 'Ana', desde: hoy, hasta: hoy, dias: 1, minutos: 480, bruto: 96, descuentos: 0, calculado: 96, monto: 96, metodo: 'YAPE', referencia: '', nota: '', estado: 'PENDIENTE', registradoPor: 'adm', creado: serverTimestamp(), ...extra });
const ex = (u, motivo, extra = {}) => ({ nombre: 'Ana', dni: '12345678', correo: correo(u), configPago: { ...CFG }, horario: H, motivo, fechaBaja: serverTimestamp(), ...extra });
const salidaAdmin = (extra = {}) => marca('col', 'adm', 'SALIDA', { timestamp: Timestamp.now(), latitud: 0, longitud: 0, distanciaMetros: 0, registradoPorAdmin: true, registradoPor: 'adm', ...extra });

const ayer = Timestamp.fromMillis(Date.now() - 24 * 60 * MIN);
async function sembrar() {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async c => {
    const db = c.firestore(), p = (r, d) => setDoc(doc(db, r), d);
    await p('usuarios/adm', { ...altaAdmin('adm'), creado: ayer });
    await p('usuarios/rival', { ...altaAdmin('rival'), creado: ayer });
    await p('codigos/' + COD, { adminId: 'adm', horario: H });
    await p('codigos/' + COD2, { adminId: 'rival', horario: H });
    await p('empresas/adm', { ...empresa(COD), fechaCreacion: ayer });
    await p('empresas/rival', { ...empresa(COD2), fechaCreacion: ayer });
    await p('usuarios/col', { ...alta('col', 'adm', COD), creado: ayer, configPago: CFG });
    await p('usuarios/otro', { ...alta('otro', 'rival', COD2), creado: ayer });
    await p('usuarios/libre', { ...alta('libre', '', ''), activo: false, creado: ayer });
    await p('usuarios/inactivo', { ...alta('inactivo', 'adm', COD), activo: false, creado: ayer });
    await p('marcajes/m1', { ...marca('col', 'adm', 'INGRESO'), timestamp: ayer });
    await p('justificaciones/j1', { ...just('col', 'adm'), creado: ayer });
    await p('alertas/a1', { ...alerta('col', 'adm'), creado: ayer });
    await p('descuentos/d1', { ...desc(), creado: ayer });
    await p('pagos/p1', { ...pago(), creado: ayer });
    await p('rostros/col', { vector: Array(128).fill(0.1), consentimiento: true, creado: ayer });
  });
}

const casos = [];
const app = (n, f) => casos.push([true, n, f]);
const ataque = (n, f) => casos.push([false, n, f]);
const poner = (u, ruta, d) => setDoc(doc(como(u), ruta), d);
const cambiar = (u, ruta, d) => updateDoc(doc(como(u), ruta), d);

// ===== Lo que la app hace de verdad (1.0.3 y la nueva) =====
app('registro de administrador: perfil, código y empresa', async () => {
  const db = como('nuevo');
  await setDoc(doc(db, 'usuarios/nuevo'), altaAdmin('nuevo'));
  await setDoc(doc(db, 'codigos/ADM-9999-Z'), { adminId: 'nuevo', horario: H });
  await setDoc(doc(db, 'empresas/nuevo'), empresa('ADM-9999-Z'));
  await updateDoc(doc(db, 'empresas/nuevo'), { pruebaPremiumHasta: Timestamp.fromMillis(Date.now() + 30 * 24 * 60 * MIN) });
});
app('código nuevo de cinco letras', () => poner('adm', 'codigos/ADM-0001-KXWTR', { adminId: 'adm', horario: H }));
app('administrador reintenta un registro interrumpido', () => poner('adm', 'usuarios/adm', altaAdmin('adm')));
app('registro de colaborador', () => poner('nuevo', 'usuarios/nuevo', alta('nuevo', 'adm', COD)));
app('registro de colaborador con C.E.', () => poner('nuevo', 'usuarios/nuevo', alta('nuevo', 'adm', COD, { tipoDocumento: 'CE', dni: '123456789' })));
app('colaborador libre se une a otra empresa', () => cambiar('libre', 'usuarios/libre', { adminId: 'adm', codigoVinculo: COD, activo: true, horario: H, horaIngresoEsperada: '08:00' }));
app('cada quien edita nombre, teléfono y foto', async () => {
  await cambiar('col', 'usuarios/col', { nombre: 'Ana María', telefono: '912345678' });
  await cambiar('col', 'usuarios/col', { foto: 'A'.repeat(30000) }); await cambiar('col', 'usuarios/col', { foto: '' });
  await cambiar('adm', 'usuarios/adm', { nombre: 'Jefa', telefono: '' });
});
app('administrador edita ficha, documento, horario y estado', async () => {
  await cambiar('adm', 'usuarios/col', { configPago: { ...CFG, tarifaPorHora: 15, trabajadorConfianza: true }, activo: false, horario: H, horaIngresoEsperada: '08:00', tipoDocumento: 'CE', dni: '123456789' });
  await cambiar('adm', 'usuarios/col', { horario: H });
});
app('administrador guarda los ajustes de su empresa', async () => {
  for (const d of [{ geocerca: { ...G, radioMetros: 150 } }, { ruc: '20123456789', razonSocial: 'Bodega SAC' }, { sshhHabilitado: false }, { modoPagoGlobal: 'AVANZADO', moneda: 'USD' }, { frecuenciaPago: 'SEMANAL', diaPago: 5 },
    { premiumHasta: Timestamp.fromMillis(Date.now() + 3 * 24 * 60 * MIN), suscripcion: { producto: 'marcaya_premium', token: 't', pedido: 'p', renovacionAutomatica: true, verificado: serverTimestamp() } }]) await cambiar('adm', 'empresas/adm', d);
  const db = como('adm'), b = writeBatch(db); b.update(doc(db, 'empresas/adm'), { horarioPredeterminado: H }); b.update(doc(db, 'codigos', COD), { horario: H }); await b.commit();
});
for (const t of ['INGRESO', 'INICIO_DESCANSO', 'FIN_DESCANSO', 'SALIDA', 'INICIO_SSHH', 'FIN_SSHH']) app('marcaje ' + t, () => marcar(como('col'), 'col', 'adm', t));
app('marcaje fuera de la zona, declarado como fuera', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { latitud: -12.1, longitud: -77.0, distanciaMetros: 7500, dentroGeocerca: false }));
app('marcaje justo en el borde de la geocerca', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { latitud: G.latitud + 99.9 / 111195, longitud: G.longitud, distanciaMetros: 99.9 }));
app('administrador registra salida y SS.HH.', async () => {
  await poner('adm', 'marcajes/s1', salidaAdmin());
  await poner('adm', 'marcajes/s2', marca('col', 'adm', 'INICIO_SSHH', { latitud: 0, longitud: 0, distanciaMetros: 0, registradoPorAdmin: true, registradoPor: 'adm' }));
});
app('administrador registra la salida olvidada de ayer', () => poner('adm', 'marcajes/s1', salidaAdmin({ timestamp: ayer, fecha: lima(ayer.toMillis()), mes: lima(ayer.toMillis()).slice(0, 7) })));
app('justificar, con y sin incidencia', async () => { await poner('col', 'justificaciones/n1', just('col', 'adm')); await poner('col', 'justificaciones/n2', just('col', 'adm', { incidencia: null })); });
app('administrador resuelve una justificación', () => cambiar('adm', 'justificaciones/j1', { estado: 'APROBADA', resuelto: serverTimestamp() }));
app('alerta de fuera de rango y GPS falso', async () => { await poner('col', 'alertas/n1', alerta('col', 'adm')); await poner('col', 'alertas/n2', alerta('col', 'adm', { tipo: 'GPS_FALSO' })); });
app('descuento y su anulación', async () => { await poner('adm', 'descuentos/n1', desc()); await deleteDoc(doc(como('adm'), 'descuentos/n1')); });
app('pago, confirmación y anulación', async () => {
  await poner('adm', 'pagos/n1', pago()); await cambiar('col', 'pagos/n1', { estado: 'CONFIRMADO', observacion: '', respondido: serverTimestamp() }); await deleteDoc(doc(como('adm'), 'pagos/n1'));
});
app('registrar la huella facial una vez', () => poner('otro', 'rostros/otro', { vector: Array(128).fill(0.1), consentimiento: true, creado: serverTimestamp() }));
app('listas del administrador', async () => {
  const db = como('adm'), q = (c, ...w) => getDocs(query(collection(db, c), where('adminId', '==', 'adm'), ...w));
  await q('usuarios', where('rol', '==', 'COLABORADOR')); await q('marcajes', where('mes', '==', mes)); await q('justificaciones', where('estado', '==', 'PENDIENTE')); await q('alertas', where('fecha', '==', hoy)); await q('descuentos', where('mes', '==', mes)); await q('pagos');
  await getDocs(collection(db, 'empresas/adm/exColaboradores'));
});
app('contar los marcajes de un mes cerrado', async () => { for (const [quien, campo] of [['adm', 'adminId'], ['col', 'colaboradorId']]) await getCountFromServer(query(collection(como(quien), 'marcajes'), where(campo, '==', quien), where('mes', '==', '2026-11'))); });
app('listas del colaborador', async () => { const db = como('col'); for (const c of ['marcajes', 'justificaciones', 'descuentos', 'pagos']) await getDocs(query(collection(db, c), where('colaboradorId', '==', 'col'))); await getDoc(doc(db, 'empresas/adm')); });
const desvinculo = { adminId: '', codigoVinculo: '', activo: false, configPago: deleteField(), horario: deleteField(), horaIngresoEsperada: deleteField() };
app('desvincular a un colaborador y luego borrar su historial', async () => {
  const db = como('adm'), b = writeBatch(db); b.set(doc(db, 'empresas/adm/exColaboradores/col'), ex('col', 'DESVINCULADO')); b.delete(doc(db, 'rostros/col')); b.update(doc(db, 'usuarios/col'), desvinculo); await b.commit();
  await deleteDoc(doc(db, 'marcajes/m1'));
});
const borrarCuenta = (extra, sinCopia) => { const db = como('col'), b = writeBatch(db); if (!sinCopia) b.set(doc(db, 'empresas/adm/exColaboradores/col'), ex('col', 'CUENTA_ELIMINADA', extra)); b.delete(doc(db, 'rostros/col')); b.delete(doc(db, 'usuarios/col')); return b.commit(); };
app('colaborador elimina su cuenta', () => borrarCuenta());
app('colaborador que volvió a la empresa elimina su cuenta', async () => {
  await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), 'empresas/adm/exColaboradores/col'), { nombre: 'Ana', motivo: 'DESVINCULADO' })); await borrarCuenta();
});
app('administrador elimina a un colaborador', async () => { const db = como('adm'), b = writeBatch(db); b.set(doc(db, 'empresas/adm/exColaboradores/col'), ex('col', 'ELIMINADO_POR_ADMIN')); b.delete(doc(db, 'rostros/col')); b.delete(doc(db, 'usuarios/col')); await b.commit(); });
app('administrador elimina toda su empresa', async () => {
  const db = como('adm'); await updateDoc(doc(db, 'empresas/adm'), { eliminando: true });
  for (const u of ['col', 'inactivo']) await updateDoc(doc(db, 'usuarios', u), desvinculo);
  for (const r of ['marcajes/m1', 'justificaciones/j1', 'alertas/a1', 'descuentos/d1', 'pagos/p1']) await deleteDoc(doc(db, r));
  const b = writeBatch(db); b.delete(doc(db, 'codigos', COD)); b.delete(doc(db, 'empresas/adm')); b.delete(doc(db, 'usuarios/adm')); await b.commit();
});

// ===== Ataques =====
ataque('sin iniciar sesión, leer un perfil', () => getDoc(doc(env.unauthenticatedContext().firestore(), 'usuarios/col')));
ataque('administrador vacía su adminId para ver a los trabajadores sin empresa', async () => { await cambiar('adm', 'usuarios/adm', { adminId: '' }); await getDocs(query(collection(como('adm'), 'usuarios'), where('adminId', '==', ''))); });
ataque('una empresa lee a los trabajadores de otra', () => getDoc(doc(como('rival'), 'usuarios/col')));
ataque('una empresa cuenta los marcajes de otra', () => getCountFromServer(query(collection(como('rival'), 'marcajes'), where('adminId', '==', 'adm'), where('mes', '==', '2026-11'))));
ataque('una empresa lee los marcajes de otra', () => getDocs(query(collection(como('rival'), 'marcajes'), where('adminId', '==', 'adm'))));
ataque('un colaborador lee a un compañero', () => getDoc(doc(como('inactivo'), 'usuarios/col')));
ataque('listar los códigos de todas las empresas', () => getDocs(collection(como('col'), 'codigos')));
ataque('colaborador se convierte en administrador', () => cambiar('col', 'usuarios/col', { rol: 'ADMINISTRADOR' }));
ataque('colaborador se sube la tarifa', () => cambiar('col', 'usuarios/col', { configPago: { ...CFG, tarifaPorHora: 999 } }));
ataque('colaborador cambia su fecha de alta para borrar faltas', () => cambiar('col', 'usuarios/col', { creado: serverTimestamp() }));
ataque('colaborador guarda campos inventados en su perfil', () => cambiar('col', 'usuarios/col', { basura: 'x'.repeat(500000) }));
ataque('nombre gigante', () => cambiar('col', 'usuarios/col', { nombre: 'x'.repeat(5000) }));
ataque('registrarse con el correo de otra persona', () => poner('nuevo', 'usuarios/nuevo', alta('nuevo', 'adm', COD, { correo: 'jefe@prueba.test' })));
ataque('registrarse en una empresa con el código de otra', () => poner('nuevo', 'usuarios/nuevo', alta('nuevo', 'adm', COD2)));
ataque('registrarse con tarifa propia', () => poner('nuevo', 'usuarios/nuevo', alta('nuevo', 'adm', COD, { configPago: CFG })));
ataque('registrarse como administrador de otra empresa', () => poner('nuevo', 'usuarios/nuevo', altaAdmin('nuevo', { adminId: 'adm' })));
ataque('administrador asciende a un colaborador a administrador', () => cambiar('adm', 'usuarios/col', { rol: 'ADMINISTRADOR' }));
ataque('administrador cambia el correo o el nombre de un colaborador', () => cambiar('adm', 'usuarios/col', { correo: 'otro@prueba.test' }));
ataque('administrador pasa un colaborador a otra empresa', () => cambiar('adm', 'usuarios/col', { adminId: 'rival' }));
ataque('colaborador desaparece sin dejar rastro', () => borrarCuenta({}, true));
ataque('colaborador falsea su tarifa al irse', () => borrarCuenta({ configPago: { ...CFG, tarifaPorHora: 500 } }));
ataque('colaborador escribe una copia suelta de ex colaborador', () => poner('col', 'empresas/adm/exColaboradores/col', ex('col', 'CUENTA_ELIMINADA')));
ataque('un colaborador crea códigos de empresa', () => poner('col', 'codigos/ADM-7777-Q', { adminId: 'col', horario: H }));
ataque('crear la empresa con Premium regalado', async () => {
  const db = como('nuevo'); await env.withSecurityRulesDisabled(async c => { await setDoc(doc(c.firestore(), 'usuarios/nuevo'), altaAdmin('nuevo')); await setDoc(doc(c.firestore(), 'codigos/ADM-9999-Z'), { adminId: 'nuevo' }); });
  await setDoc(doc(db, 'empresas/nuevo'), empresa('ADM-9999-Z', { premiumHasta: Timestamp.fromMillis(Date.now() + 9e11) }));
});
ataque('administrador se asigna el plan VIP', () => cambiar('adm', 'empresas/adm', { plan: 'VIP' }));
ataque('administrador extiende Premium un año', () => cambiar('adm', 'empresas/adm', { premiumHasta: Timestamp.fromMillis(Date.now() + 365 * 24 * 60 * MIN) }));
ataque('campos inventados en la empresa', () => cambiar('adm', 'empresas/adm', { basura: 'x'.repeat(500000) }));
ataque('colaborador mueve la geocerca a su casa', () => cambiar('col', 'empresas/adm', { geocerca: { ...G, latitud: -12.2 } }));
ataque('marcar con la fecha de ayer (reloj cambiado)', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { fecha: lima(ayer.toMillis()), mes: lima(ayer.toMillis()).slice(0, 7) }));
ataque('marcar con hora propia en vez de la del servidor', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { timestamp: Timestamp.fromMillis(Date.now() - 60 * MIN) }));
ataque('decir "dentro de la zona" estando a 7 km', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { latitud: -12.1, longitud: -77.0 }));
ataque('marcar ingreso sin rostro', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { validacionFacial: false }));
ataque('marcar dos veces en menos de un minuto', async () => { await marcar(como('col'), 'col', 'adm', 'INGRESO'); await marcar(como('col'), 'col', 'adm', 'SALIDA'); });
ataque('marcar por un compañero', () => marcar(como('inactivo'), 'col', 'adm', 'INGRESO'));
ataque('marcar estando dado de baja', () => marcar(como('inactivo'), 'inactivo', 'adm', 'INGRESO'));
ataque('marcaje con datos basura', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { basura: 'x'.repeat(500000) }));
ataque('marcaje con mes distinto a la fecha', () => marcar(como('col'), 'col', 'adm', 'INGRESO', { mes: '2020-01' }));
ataque('colaborador modifica su marcaje', () => cambiar('col', 'marcajes/m1', { tipo: 'SALIDA' }));
ataque('administrador cambia la hora de un marcaje', () => cambiar('adm', 'marcajes/m1', { timestamp: Timestamp.now() }));
ataque('administrador borra un marcaje de su trabajador activo', () => deleteDoc(doc(como('adm'), 'marcajes/m1')));
ataque('administrador registra una salida futura', () => poner('adm', 'marcajes/s1', salidaAdmin({ timestamp: Timestamp.fromMillis(Date.now() + 60 * MIN) })));
ataque('administrador registra salida a un trabajador ajeno', () => poner('adm', 'marcajes/s1', salidaAdmin({ colaboradorId: 'otro' })));
ataque('colaborador aprueba su propia justificación', () => cambiar('col', 'justificaciones/j1', { estado: 'APROBADA', resuelto: serverTimestamp() }));
ataque('justificación gigante', () => poner('col', 'justificaciones/n1', just('col', 'adm', { detalle: 'x'.repeat(500000) })));
ataque('justificación dirigida a otra empresa', () => poner('col', 'justificaciones/n1', just('col', 'rival')));
ataque('trabajador sin empresa llena la base de justificaciones', () => poner('libre', 'justificaciones/n1', just('libre', '')));
ataque('alerta gigante', () => poner('col', 'alertas/n1', alerta('col', 'adm', { detalle: 'x'.repeat(500000) })));
ataque('alerta con la fecha de otro día', () => poner('col', 'alertas/n1', alerta('col', 'adm', { fecha: '2020-01-01' })));
ataque('descuento desmedido', () => poner('adm', 'descuentos/n1', desc({ monto: 1e12 })));
ataque('colaborador borra su descuento', () => deleteDoc(doc(como('col'), 'descuentos/d1')));
ataque('colaborador cambia el monto de su pago', () => cambiar('col', 'pagos/p1', { monto: 1 }));
ataque('colaborador reemplaza su rostro registrado', () => poner('col', 'rostros/col', { vector: Array(128).fill(0.9), consentimiento: true, creado: serverTimestamp() }));
ataque('una empresa lee el rostro de un trabajador ajeno', () => getDoc(doc(como('rival'), 'rostros/col')));
ataque('escribir en una colección que no existe', () => poner('col', 'loquesea/x', { a: 1 }));

let mal = 0;
for (const [debePasar, nombre, f] of casos) {
  await sembrar();
  try { await (debePasar ? assertSucceeds(f()) : assertFails(f())); }
  catch (e) { mal++; console.log(`${debePasar ? 'APP ROTA   ' : 'ATAQUE PASA'} | ${nombre}${debePasar ? ' | ' + String(e.message).slice(0, 400) : ''}`); }
}
console.log(`${casos.length} casos (${casos.filter(c => c[0]).length} de la app, ${casos.filter(c => !c[0]).length} ataques): ${mal} con problema`);
await env.cleanup();
process.exit(mal ? 1 : 0);
