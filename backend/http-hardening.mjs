// Limites conservadores para uma instância Node atrás de um proxy HTTPS.
// Eles não substituem rate limiting no proxy e monitoramento da hospedagem.
export function hardenHttpServer(server) {
  server.headersTimeout = 15_000;
  server.requestTimeout = 30_000;
  server.keepAliveTimeout = 5_000;
  server.maxRequestsPerSocket = 100;
  server.timeout = 35_000;
  return server;
}
