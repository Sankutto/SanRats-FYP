FROM node:18-alpine

WORKDIR /app

# Copy package files
COPY package*.json ./

# Install dependencies
RUN npm install

# Copy worker code
COPY index.js ./

# Create logs directory
RUN mkdir -p /app/logs

CMD ["node", "index.js"]
