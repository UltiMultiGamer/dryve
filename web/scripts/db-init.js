// Создать схему и загрузить тестовые данные в PostgreSQL по DATABASE_URL.
// Запуск: DATABASE_URL=postgres://... npm run db:init
import { readFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import pg from 'pg';

const url = process.env.DATABASE_URL;
if (!url) {
	console.error('Задайте DATABASE_URL');
	process.exit(1);
}
const dir = resolve(process.cwd(), process.env.DRYVE_DB_DIR ?? '../db');
const client = new pg.Client({
	connectionString: url,
	ssl: process.env.DATABASE_SSL === 'true' ? { rejectUnauthorized: false } : undefined
});
await client.connect();
for (const file of ['schema.sql', 'seed.sql']) {
	await client.query(await readFile(resolve(dir, file), 'utf8'));
	console.log(`✓ ${file}`);
}
await client.end();
