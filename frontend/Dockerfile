# ---------- Build stage: compile the React app to static files ----------
FROM node:24-alpine AS build
WORKDIR /app

# Install dependencies first, so this layer is cached when only the source changes
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

# ---------- Run stage: nginx serves the files and proxies /api to the gateway ----------
FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
