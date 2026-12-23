// End-to-end прогон основного бизнес-процесса + снимки экрана для отчёта.
import { createRequire } from 'node:module';
const { chromium } = createRequire(import.meta.url)('playwright');
import { mkdirSync } from 'node:fs';

const BASE = process.env.BASE ?? 'http://localhost:4173';
const OUT = process.argv[2] ?? './shots';
mkdirSync(OUT, { recursive: true });

const browser = await chromium.launch();
const ctx = await browser.newContext({ viewport: { width: 1360, height: 900 }, deviceScaleFactor: 2, locale: 'ru-RU' });
// тайлы карты недоступны из песочницы — отдаём пустую светлую плитку
await ctx.route(/tile\.openstreetmap\.org/, (r) => r.fulfill({ status: 200, contentType: 'image/svg+xml',
	body: '<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256"><rect width="256" height="256" fill="#eef2ec"/><path d="M0 128H256M128 0V256" stroke="#e1e8df" stroke-width="2"/></svg>' }));
const page = await ctx.newPage();
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
page.on('console', (m) => m.type() === 'error' && !/tile|favicon|fonts|bootstrap-icons|ERR_/.test(m.text()) && errors.push(m.text()));

const shot = async (name, full = false) => {
	await page.waitForTimeout(400);
	await page.screenshot({ path: `${OUT}/${name}.png`, fullPage: full });
};
const act = async (selector) => {
	await Promise.all([
		page.waitForResponse((r) => r.request().method() === 'POST' && r.url().includes('/trip')),
		page.click(selector)
	]);
	await page.waitForLoadState('networkidle');
	await page.waitForTimeout(300);
};
const check = (cond, msg) => { if (!cond) throw new Error('FAIL: ' + msg); console.log('ok  ', msg); };

await page.goto(BASE + '/');
await shot('01_home');

await page.goto(BASE + '/login');
await page.click('button[type=submit]');
await page.waitForURL('**/map');
check(page.url().endsWith('/map'), 'вход демо-пользователя');
await page.waitForSelector('.dv-car');
await shot('02_map');

// бронирование первой (ближайшей) машины
await page.click('form[action="?/reserve"] button');
await page.waitForURL('**/trip');
check(await page.isVisible('text=Забронирован'), 'бронирование создано');
await shot('03_trip_reserved');

// повторная бронь другой машины должна быть отклонена (двойное бронирование)
await page.goto(BASE + '/map');
const buttons = await page.$$('.cars .car');
await buttons[1].click();
await page.click('form[action="?/reserve"] button');
await page.waitForSelector('.alert');
check((await page.textContent('.alert')).includes('активная поездка'), 'вторая бронь отклонена');

await page.goto(BASE + '/trip');
await act('form[action="?/forward"] button[value="15"]');
await act('form[action="?/forward"] button[value="15"]'); // 30 мин брони → 10 платных
await act('form[action="?/start"] button');
await act('form[action="?/forward"] button[value="15"]');
await act('form[action="?/park"] button');
await act('form[action="?/forward"] button[value="5"]');
await act('form[action="?/resume"] button');
await act('form[action="?/forward"] button[value="15"]');
check(await page.isVisible('text=Завершить поездку'), 'поездка в пути, панель завершения доступна');

// запретная зона
await page.click('button:has-text("Красная площадь")');
check(await page.isDisabled('form[action="?/finish"] button.btn-primary'), 'завершение у Кремля заблокировано');
await shot('04_trip_forbidden');

// аэропорт: платное завершение
await page.click('button:has-text("Шереметьево")');
await page.fill('#distance', '34.5');
await shot('05_trip_airport');
await page.click('form[action="?/finish"] button.btn-primary');
await page.waitForSelector('text=Поездка завершена');
const total = await page.textContent('.invoice .total-sum');
console.log('     счёт:', total.trim());
check(await page.isVisible('text=сбор'), 'начислен сбор за аэропорт');
await shot('06_invoice');

await page.goto(BASE + '/trips');
await shot('07_history');
await page.goto(BASE + '/cars/1?min=170&wait=10&km=65');
check(await page.isVisible('text=выгоднее'), 'подбор выгодного тарифа');
await shot('08_car_tariffs');
await page.goto(BASE + '/tariffs');
await shot('09_tariffs', true);
await page.goto(BASE + '/fleet');
await page.waitForSelector('.dv-car');
await shot('10_fleet', true);
await page.goto(BASE + '/profile');
await shot('11_profile');

// мобильная версия (основная): экран смартфона 390 × 664, отдельная сессия
await page.close();
const mctx = await browser.newContext({ viewport: { width: 390, height: 664 }, deviceScaleFactor: 3, isMobile: true,
	hasTouch: true, locale: 'ru-RU' });
await mctx.route(/tile\.openstreetmap\.org/, (r) => r.fulfill({ status: 200, contentType: 'image/svg+xml',
	body: '<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256"><rect width="256" height="256" fill="#eef2ec"/><path d="M0 128H256M128 0V256" stroke="#e1e8df" stroke-width="2"/></svg>' }));
const m = await mctx.newPage();
m.on('pageerror', (e) => errors.push(e.message));
const mshot = async (name) => {
	await m.mouse.move(1, 1); // убрать всплывающие подсказки карты после нажатий
	await m.waitForTimeout(500);
	await m.screenshot({ path: `${OUT}/${name}.png` });
};
const mact = async (selector) => {
	await Promise.all([
		m.waitForResponse((r) => r.request().method() === 'POST' && r.url().includes('/trip')),
		m.click(selector)
	]);
	await m.waitForLoadState('networkidle');
	await m.waitForTimeout(300);
};
await m.goto(BASE + '/login');
await m.click('button[type=submit]');
await m.waitForURL('**/map');
await m.waitForSelector('.dv-car');
const overflow = await m.evaluate(() => document.documentElement.scrollWidth > window.innerWidth + 1);
check(!overflow, 'нет горизонтальной прокрутки на ширине 390 px');
check(await m.isVisible('.cta-bar button'), 'кнопка бронирования закреплена внизу экрана');
await mshot('12_mobile_map');
await m.evaluate(() => { const e = document.querySelector('.selected'); window.scrollTo(0, e.getBoundingClientRect().top + scrollY - 70); });
await mshot('13_mobile_car');
await m.click('form[action="?/reserve"] button');
await m.waitForURL('**/trip');
await m.evaluate(() => window.scrollTo(0, 0));
await mshot('14_mobile_reserved');
await mact('form[action="?/start"] button');
await mact('form[action="?/forward"] button[value="15"]');
await m.evaluate(() => window.scrollTo(0, 0));
await mshot('15_mobile_driving');
await m.click('button:has-text("Красная площадь")');
check(await m.isDisabled('form[action="?/finish"] button.btn-primary'), 'мобильная версия: завершение у Кремля заблокировано');
await m.evaluate(() => { const h = [...document.querySelectorAll('h3')].find((e) => e.textContent.includes('Завершить поездку'));
	window.scrollTo(0, h.getBoundingClientRect().top + scrollY - 260); });
await mshot('16_mobile_forbidden');
await m.click('button:has-text("Тверская")');
await m.click('form[action="?/finish"] button.btn-primary');
await m.waitForSelector('text=Поездка завершена');
await m.mouse.move(5, 5);
await m.evaluate(() => window.scrollTo(0, 0));
await mshot('17_mobile_invoice');

console.log(errors.length ? 'ошибки в консоли:\n' + errors.join('\n') : 'ошибок в консоли нет');
await browser.close();
