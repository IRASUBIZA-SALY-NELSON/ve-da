FROM node:22-alpine
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev
COPY src ./src
COPY migrations ./migrations
ENV PORT=8787 HOST=0.0.0.0
# DATABASE_URL must be provided at run time (never baked into the image).
EXPOSE 8787
USER node
CMD ["node", "src/index.js"]
