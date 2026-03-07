# Build stage
FROM node:18-alpine as build

WORKDIR /app

# Accept build arg
ARG VITE_API_BASE_URL=http://localhost:8081

# Copy package files
COPY package*.json ./

# Install dependencies
RUN npm i

# Copy source code
COPY . .

# Create .env file for build
RUN echo "VITE_API_BASE_URL=${VITE_API_BASE_URL}" > .env

# Build the app
RUN npm run build

# Production stage
FROM nginx:alpine

# Copy built files to nginx
COPY --from=build /app/dist /usr/share/nginx/html

# Copy nginx configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Expose port 80
EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
