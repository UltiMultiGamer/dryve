// Подключение к СУБД PostgreSQL.
//  • DATABASE_URL задан — используется сервер PostgreSQL (пул соединений pg).
//  • DATABASE_URL не задан — запускается встроенный PostgreSQL (PGlite, WebAssembly)
//    и загружаются те же скрипты db/schema.sql и db/seed.sql. Это позволяет
//    запустить проект без установки СУБД; SQL-диалект и схема те же самые.
import { readFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { env } from '$env/dynamic/private';

let instance;

export function db() {
	instance ??= connect().catch((error) => {
		instance = undefined;
		throw error;
	});
	return instance;
}

async function connect() {
	if (env.DATABASE_URL) {
		const { default: pg } = await import('pg');
		pg.types.setTypeParser(1700, Number); // NUMERIC -> number (суммы до копеек)
		const pool = new pg.Pool({
			connectionString: env.DATABASE_URL,
			ssl: env.DATABASE_SSL === 'true' ? { rejectUnauthorized: false } : undefined,
			options: '-c search_path=dryve,public',
			max: 5
		});
		return {
			kind: 'postgres',
			query: (text, params) => pool.query(text, params),
			async transaction(fn) {
				const client = await pool.connect();
				try {
					await client.query('BEGIN');
					const result = await fn((text, params) => client.query(text, params));
					await client.query('COMMIT');
					return result;
				} catch (error) {
					await client.query('ROLLBACK');
					throw error;
				} finally {
					client.release();
				}
			}
		};
	}

	const { PGlite, types } = await import('@electric-sql/pglite');
	const lite = new PGlite({ parsers: { [types.NUMERIC]: Number } });
	const dir = resolve(process.cwd(), env.DRYVE_DB_DIR ?? '../db');
	await lite.exec(await readFile(resolve(dir, 'schema.sql'), 'utf8'));
	await lite.exec(await readFile(resolve(dir, 'seed.sql'), 'utf8'));
	await lite.exec('SET search_path TO dryve, public');
	console.log('[dryve] DATABASE_URL не задан: используется встроенный PostgreSQL (PGlite) с тестовыми данными');
	return {
		kind: 'pglite',
		query: (text, params) => lite.query(text, params),
		transaction: (fn) => lite.transaction((tx) => fn((text, params) => tx.query(text, params)))
	};
}

export async function query(text, params = []) {
	return (await db()).query(text, params);
}

export async function rows(text, params = []) {
	return (await query(text, params)).rows;
}

export async function one(text, params = []) {
	return (await query(text, params)).rows[0] ?? null;
}

export async function transaction(fn) {
	return (await db()).transaction(fn);
}
