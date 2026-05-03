const HtmlWebpackPlugin = require('html-webpack-plugin');
const { ModuleFederationPlugin } = require('webpack').container;
const path = require('path');

module.exports = (env, argv) => {
  const isProduction = argv.mode === 'production';

  return {
    entry: './src/index.tsx',
    mode: isProduction ? 'production' : 'development',
    devtool: isProduction ? 'source-map' : 'eval-source-map',
    output: {
      path: path.resolve(__dirname, 'dist'),
      filename: '[name].[contenthash].js',
      chunkFilename: '[name].[contenthash].js',
      clean: true,
      publicPath: 'auto',
    },
    resolve: {
      extensions: ['.tsx', '.ts', '.js', '.jsx'],
      alias: {
        '@': path.resolve(__dirname, 'src'),
        '@sanrats/types': path.resolve(__dirname, '../../shared/types'),
        '@sanrats/utils': path.resolve(__dirname, '../../shared/utils'),
      },
    },
    module: {
      rules: [
        {
          test: /\.tsx?$/,
          use: 'ts-loader',
          exclude: /node_modules/,
        },
        {
          test: /\.css$/,
          use: [
            'style-loader',
            'css-loader',
            {
              loader: 'postcss-loader',
              options: {
                postcssOptions: {
                  plugins: [
                    require('tailwindcss'),
                    require('autoprefixer'),
                  ],
                },
              },
            },
          ],
        },
        {
          test: /\.(png|svg|jpg|jpeg|gif)$/i,
          type: 'asset/resource',
        },
      ],
    },
    plugins: [
      new ModuleFederationPlugin({
        name: 'shell',
        // RESEARCH-GRADE ARCHITECTURE: No hardcoded remotes!
        // Remotes are loaded dynamically at runtime via useDynamicRemote hook.
        // This enables true runtime composition without rebuilds.
        // See: src/hooks/useDynamicRemote.ts
        remotes: {},
        shared: {
          react: {
            singleton: true,
            requiredVersion: '^19.1.1',
            eager: false,
          },
          'react-dom': {
            singleton: true,
            requiredVersion: '^19.1.1',
            eager: false,
          },
          'react-router-dom': {
            singleton: true,
            requiredVersion: '^6.22.0',
            eager: false,
          },
          // Performance: Share common libraries to reduce remote bundle sizes by ~60%
          '@sanrats/types': {
            singleton: true,
            eager: true,
          },
          '@sanrats/utils': {
            singleton: true,
            eager: true,
          },
        },
      }),
      new HtmlWebpackPlugin({
        template: './public/index.html',
        favicon: './public/favicon.ico',
      }),
    ],
    devServer: {
      port: 4000,
      hot: true,
      historyApiFallback: true,
      headers: {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Methods': 'GET, POST, PUT, DELETE, PATCH, OPTIONS',
        'Access-Control-Allow-Headers': 'X-Requested-With, content-type, Authorization',
      },
    },
    optimization: {
      splitChunks: {
        chunks: 'all',
        cacheGroups: {
          // Performance: Split vendor code for better caching
          vendor: {
            test: /[\\/]node_modules[\\/]/,
            name: 'vendors',
            priority: 10,
            reuseExistingChunk: true,
          },
          // Performance: Separate React & React-DOM for long-term caching
          react: {
            test: /[\\/]node_modules[\\/](react|react-dom)[\\/]/,
            name: 'react-vendors',
            priority: 20,
            reuseExistingChunk: true,
          },
          // Performance: Separate common code into shared chunk
          common: {
            minChunks: 2,
            priority: 5,
            reuseExistingChunk: true,
            enforce: true,
          },
        },
      },
      // Performance: Better runtime chunk handling
      runtimeChunk: 'single',
      // Performance: Optimize module IDs for better caching
      moduleIds: 'deterministic',
    },
  };
};
