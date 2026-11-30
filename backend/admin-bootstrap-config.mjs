// Validação isolada: sem conexão com banco, logs de senha ou alterações.
export function checkAdminBootstrapConfig(env) {
  const errors = [];
  const username = env.NEXUS_ADMIN_USERNAME || '';
  const password = env.NEXUS_ADMIN_PASSWORD || '';
  if (!/^[a-zA-Z0-9_.-]{3,80}$/.test(username)) {
    errors.push('NEXUS_ADMIN_USERNAME: use de 3 a 80 letras, números, ponto, traço ou sublinhado');
  }
  if (typeof password !== 'string' || password.length < 12) {
    errors.push('NEXUS_ADMIN_PASSWORD: use pelo menos 12 caracteres');
  }
  if (typeof password === 'string' && password.length > 1024) {
    errors.push('NEXUS_ADMIN_PASSWORD: tamanho excedido');
  }
  if (!env.DATABASE_URL) errors.push('DATABASE_URL: conexão do banco não configurada');
  return errors;
}
