import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({
  // Relative paths, so the same build works at a repo sub-path on GitHub Pages
  // and at the root of any other host. The router uses the hash, so no rewrite rule is needed.
  base: './',
  plugins: [
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.svg', 'icons/icon-192.png', 'icons/icon-512.png'],
      manifest: {
        name: 'CBL Life Manager',
        short_name: 'CBL Life Manager',
        description:
          'A private, offline-first life manager for tasks, notes, calendar, routines, khata and documents.',
        theme_color: '#063231',
        background_color: '#F5F5F2',
        display: 'standalone',
        orientation: 'portrait',
        start_url: './',
        scope: './',
        // "Share to CBL" in the phone share menu opens the share page with
        // the shared title, text and link. Hash routing means a GET fits.
        share_target: {
          action: './',
          method: 'GET',
          params: { title: 'title', text: 'text', url: 'url' },
        },
        categories: ['productivity', 'lifestyle'],
        shortcuts: [
          {
            name: 'Add a task',
            short_name: 'Task',
            description: 'Jump to your task list',
            url: './#/tasks',
            icons: [{ src: 'icons/icon-192.png', sizes: '192x192' }],
          },
          {
            name: 'Write a note',
            short_name: 'Note',
            description: 'Open notes',
            url: './#/notes',
            icons: [{ src: 'icons/icon-192.png', sizes: '192x192' }],
          },
          {
            name: 'Open khata',
            short_name: 'Khata',
            description: 'See what you gave and took',
            url: './#/khata',
            icons: [{ src: 'icons/icon-192.png', sizes: '192x192' }],
          },
          {
            name: 'Search everything',
            short_name: 'Search',
            description: 'Search all your data',
            url: './#/search',
            icons: [{ src: 'icons/icon-192.png', sizes: '192x192' }],
          },
        ],
        icons: [
          { src: 'icons/icon-192.png', sizes: '192x192', type: 'image/png', purpose: 'any' },
          { src: 'icons/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'any' },
          {
            src: 'icons/icon-maskable-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,svg,png,woff2}'],
        navigateFallback: 'index.html',
        cleanupOutdatedCaches: true,
      },
      devOptions: { enabled: false },
    }),
  ],
})
