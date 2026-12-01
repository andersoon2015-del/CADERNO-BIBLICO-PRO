FROM node:22-alpine
WORKDIR /app
ENV NODE_ENV=production
COPY package.json ./
RUN npm install --omit=dev --no-audit --no-fund && npm cache clean --force
COPY auth.mjs admin-bootstrap-config.mjs http-hardening.mjs bootstrap-admin.mjs server.mjs admin.html admin.js ./
USER node
EXPOSE 4000
CMD ["node","server.mjs"]
