// Dataset sintetico para las corridas de carga de F-039 (TP5).
//
// Clona una actividad existente en lugar de construir el documento a mano: asi los tipos
// delicados (Duration, LocalTime, BigDecimal, UUID binario) quedan exactamente como los
// escribe Spring Data, sin depender de que este script conozca el mapeo.
//
// Uso, desde deploy/:
//   docker compose -f compose.local.yml exec -T mongo mongosh plancast --quiet \
//     --eval "var TOTAL=500" --file seed/search-dataset.js
//
// Idempotente: borra las actividades sembradas antes de volver a sembrar, asi las dos
// corridas del experimento ven exactamente el mismo dataset.

const TARGET = typeof TOTAL === "number" ? TOTAL : 500;
const MARKER = "[carga]";

// 1. Punto de partida: una actividad real, no sembrada.
const base = db.activities.findOne({ title: { $not: /^\[carga\]/ } });
if (!base) {
	throw new Error(
		"No hay ninguna actividad de referencia. Crea una desde la aplicacion y volve a correr esto."
	);
}

// 2. Limpieza de corridas anteriores.
const borradas = db.activities.deleteMany({ title: { $regex: "^\\[carga\\]" } }).deletedCount;

// 3. Distribucion declarada, para poder reproducir el experimento.
const TIPOS = ["AIRE_LIBRE", "TECHADA", "MIXTA"];
const ESTADOS = ["PROPUESTA", "CONFIRMADA", "REPROGRAMADA"];
const CIUDADES = [
	{ nombre: "Palermo", lat: -34.5780, lng: -58.4260 },
	{ nombre: "Tigre", lat: -34.4260, lng: -58.5796 },
	{ nombre: "La Plata", lat: -34.9205, lng: -57.9536 },
	{ nombre: "Quilmes", lat: -34.7203, lng: -58.2540 },
];

// Fecha de referencia: medianoche UTC de hoy. Las actividades se reparten en los 30 dias
// siguientes, de modo que caigan dentro del horizonte de pronostico y del rango de busqueda.
const referencia = new Date();
referencia.setUTCHours(0, 0, 0, 0);

const lote = [];
for (let i = 0; i < TARGET; i++) {
	const copia = Object.assign({}, base);
	delete copia._id;
	delete copia.version;

	const ciudad = CIUDADES[i % CIUDADES.length];
	const dia = i % 30;
	const hora = 8 + (i % 12);

	const inicio = new Date(referencia.getTime());
	inicio.setUTCDate(inicio.getUTCDate() + dia);
	inicio.setUTCHours(hora, 0, 0, 0);

	copia.externalId = UUID();
	copia.title = `${MARKER} Actividad ${String(i + 1).padStart(4, "0")}`;
	copia.description = "Actividad sintetica para las pruebas de carga de la entrega 5.";
	copia.activityType = TIPOS[i % TIPOS.length];
	copia.status = ESTADOS[i % ESTADOS.length];
	copia.locationName = ciudad.nombre;
	copia.scheduledAt = inicio;
	copia.participants = [];
	copia.createdAt = new Date();
	copia.updatedAt = new Date();

	lote.push(copia);
}

const insertadas = db.activities.insertMany(lote).insertedIds;

// 4. Resumen reproducible: esto es lo que se copia al README.
print("");
print("Dataset de carga F-039");
print(`  referencia UTC          ${referencia.toISOString()}`);
print(`  borradas (corrida prev) ${borradas}`);
print(`  insertadas              ${Object.keys(insertadas).length}`);
print(`  total en la coleccion   ${db.activities.countDocuments({})}`);
print(`  reparto por estado      ${JSON.stringify(
	db.activities.aggregate([
		{ $group: { _id: "$status", n: { $sum: 1 } } },
		{ $sort: { _id: 1 } },
	]).toArray()
)}`);
print(`  indices en activities   ${JSON.stringify(db.activities.getIndexes().map((i) => i.name))}`);
print("");
