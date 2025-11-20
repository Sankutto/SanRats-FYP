// Module Federation requires async initialization for shared modules
// This file dynamically imports bootstrap.tsx to allow proper initialization
console.log('Index: Loading bootstrap...');

import('./bootstrap')
  .then(() => {
    console.log('Index: Bootstrap loaded successfully');
  })
  .catch(err => {
    console.error('Index: Failed to load bootstrap:', err);
  });
