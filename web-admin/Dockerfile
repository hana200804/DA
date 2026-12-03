FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
ARG VITE_DATA_MODE=api
ENV VITE_DATA_MODE=$VITE_DATA_MODE
RUN npm run build

FROM nginx:stable-alpine
ENV SIGNA_TARGET=http://nginx:80
ENV NGINX_ENVSUBST_FILTER="^SIGNA_TARGET$"
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 3000
CMD ["nginx", "-g", "daemon off;"]
