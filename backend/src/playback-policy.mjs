// A regra é aplicada dentro de uma transação com bloqueio por usuário no PostgreSQL.
export const MAX_SCREENS = 3;
export const SESSION_TTL_SECONDS = 90;
export function canStartPlayback(activeSessions, limit = MAX_SCREENS) {
  return Number.isInteger(activeSessions) && Number.isInteger(limit) &&
    activeSessions >= 0 && limit > 0 && activeSessions < limit;
}
export function safeStreamUrl(raw) {
  if (typeof raw !== 'string') return null;
  try {
    const url = new URL(raw);
    return ['http:', 'https:'].includes(url.protocol) &&
      !url.username && !url.password ? url.toString() : null;
  } catch { return null; }
}
