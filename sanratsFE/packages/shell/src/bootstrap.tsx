import React from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';

// Import the full app
import App from './App';

console.log('Bootstrap: Starting application...');

const container = document.getElementById('root');
if (!container) {
  console.error('Root element not found!');
  throw new Error('Root element not found');
}

console.log('Bootstrap: Root element found, creating React root...');

const root = createRoot(container);

console.log('Bootstrap: Rendering app...');

root.render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);

console.log('Bootstrap: App rendered!');
