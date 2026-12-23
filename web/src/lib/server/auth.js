// Аутентификация: пароли — scrypt, сессия — подписанная HMAC cookie.
import { createHmac, randomBytes, scryptSync, timingSafeEqual } from 'node:crypto';
import { env } from '$env/dynamic/private';

export const SESSION_COOKIE = 'dryve_session';
const MAX_AGE = 60 * 60 * 24 * 7;

const secret = () => env.SESSION_SECRET ?? 'dryve-dev-secret-change-me';

export function hashPassword(password, salt = randomBytes(12).toString('hex')) {
	return `scrypt$${salt}$${scryptSync(password, salt, 64).toString('hex')}`;
}

export function verifyPassword(password, stored) {
	const [algo, salt, hex] = String(stored).split('$');
	if (algo !== 'scrypt' || !salt || !hex) return false;
	const expected = Buffer.from(hex, 'hex');
	const actual = scryptSync(password, salt, expected.length);
	return timingSafeEqual(expected, actual);
}

function sign(value) {
	return createHmac('sha256', secret()).update(value).digest('base64url');
}

export function createSession(cookies, customerId, secure) {
	const expires = Math.floor(Date.now() / 1000) + MAX_AGE;
	const value = `${customerId}.${expires}`;
	cookies.set(SESSION_COOKIE, `${value}.${sign(value)}`, {
		path: '/',
		httpOnly: true,
		sameSite: 'lax',
		secure,
		maxAge: MAX_AGE
	});
}

export function readSession(cookies) {
	const raw = cookies.get(SESSION_COOKIE);
	if (!raw) return null;
	const [id, expires, mac] = raw.split('.');
	if (!id || !expires || !mac) return null;
	const expected = sign(`${id}.${expires}`);
	if (mac.length !== expected.length || !timingSafeEqual(Buffer.from(mac), Buffer.from(expected))) return null;
	if (Number(expires) < Date.now() / 1000) return null;
	return Number(id);
}

export function clearSession(cookies) {
	cookies.delete(SESSION_COOKIE, { path: '/' });
}
