# ==================== 构建阶段 ====================
FROM node:20-alpine AS build
WORKDIR /app

# 先装依赖，利用层缓存
COPY package.json package-lock.json ./
RUN npm ci

# 拷贝源码并构建产物 dist
COPY . .
RUN npm run build

# ==================== 运行阶段（Nginx 托管 + 同源反代后端）====================
FROM nginx:alpine

RUN rm -f /etc/nginx/conf.d/default.conf
COPY nginx.conf.template /etc/nginx/mall.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

# PORT 由 Railway 注入；BACKEND_URL 指向后端服务私网地址
ENV PORT=8080

# 仅替换 PORT 与 BACKEND_URL，避免把 nginx 的 $uri/$host 等变量误替换
CMD ["/bin/sh", "-c", "envsubst '${PORT} ${BACKEND_URL}' < /etc/nginx/mall.conf.template > /etc/nginx/conf.d/default.conf && exec nginx -g 'daemon off;'"]
