const HtmlWebpackPlugin = require('html-webpack-plugin');
const { ModuleFederationPlugin } = require('webpack').container;
const path = require('path');

module.exports = {
  entry: './src/index.ts',
  mode: 'development',
  devServer: {
    port: 3005,
    hot: true,
    headers: {
      'Access-Control-Allow-Origin': '*',
    },
  },
  output: {
    publicPath: 'auto',
  },
  resolve: {
    extensions: ['.tsx', '.ts', '.js'],
    alias: {
      '@sanrats/types': path.resolve(__dirname, '../../shared/types'),
      '@sanrats/utils': path.resolve(__dirname, '../../shared/utils'),
    },
  },
  module: {
    rules: [
      {
        test: /\.tsx?$/,
        loader: 'ts-loader',
        exclude: /node_modules/,
      },
    ],
  },
  plugins: [
    new ModuleFederationPlugin({
      name: 'techProjectApproval',
      filename: 'remoteEntry.js',
      exposes: {
        './ProjectBasedApproval': './src/ProjectBasedApproval',
      },
      shared: {
        react: { singleton: true, requiredVersion: '^19.1.1', eager: false },
        'react-dom': { singleton: true, requiredVersion: '^19.1.1', eager: false },
        // Performance: Share types and utils to reduce bundle size
        '@sanrats/types': { singleton: true, eager: true },
        '@sanrats/utils': { singleton: true, eager: true },
      },
    }),
    new HtmlWebpackPlugin({
      template: './public/index.html',
    }),
  ],
};
