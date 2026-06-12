import {themes as prismThemes} from 'prism-react-renderer';
import type {Config} from '@docusaurus/types';
import type * as Preset from '@docusaurus/preset-classic';

// This runs in Node.js - Don't use client-side code here (browser APIs, JSX...)

const config: Config = {
  title: 'Pianisticism 設計ドキュメント',
  tagline: '目標と現状のギャップを埋めるAIピアノレッスン',
  favicon: 'img/favicon.ico',

  // Future flags, see https://docusaurus.io/docs/api/docusaurus-config#future
  future: {
    v4: true, // Improve compatibility with the upcoming Docusaurus v4
  },

  // Set the production url of your site here
  url: 'https://your-docusaurus-site.example.com',
  // Set the /<baseUrl>/ pathname under which your site is served
  // For GitHub pages deployment, it is often '/<projectName>/'
  baseUrl: '/',

  // GitHub pages deployment config.
  organizationName: 'YusukeIwaki',
  projectName: 'pianisticism',

  onBrokenLinks: 'throw',

  // html lang を日本語に設定
  i18n: {
    defaultLocale: 'ja',
    locales: ['ja'],
  },

  // Mermaid を有効化
  markdown: {
    mermaid: true,
    hooks: {
      onBrokenMarkdownLinks: 'throw',
    },
  },
  themes: ['@docusaurus/theme-mermaid'],

  presets: [
    [
      'classic',
      {
        docs: {
          sidebarPath: './sidebars.ts',
          editUrl:
            'https://github.com/YusukeIwaki/pianisticism/tree/main/docs/',
        },
        blog: false,
        theme: {
          customCss: './src/css/custom.css',
        },
      } satisfies Preset.Options,
    ],
  ],

  themeConfig: {
    image: 'img/docusaurus-social-card.jpg',
    colorMode: {
      respectPrefersColorScheme: true,
    },
    navbar: {
      title: 'Pianisticism',
      logo: {
        alt: 'Pianisticism Logo',
        src: 'img/logo.svg',
      },
      items: [
        {
          type: 'docSidebar',
          sidebarId: 'docsSidebar',
          position: 'left',
          label: '設計ドキュメント',
        },
        {
          to: '/icon-export',
          label: 'アイコン',
          position: 'left',
        },
        {
          href: 'https://github.com/YusukeIwaki/pianisticism',
          label: 'GitHub',
          position: 'right',
        },
      ],
    },
    footer: {
      style: 'dark',
      links: [
        {
          title: 'ドキュメント',
          items: [
            {
              label: '概要と概念モデル',
              to: '/docs/intro',
            },
            {
              label: 'アーキテクチャ',
              to: '/docs/architecture',
            },
            {
              label: '指摘観点カタログ',
              to: '/docs/improvement-requests',
            },
          ],
        },
        {
          title: 'リンク',
          items: [
            {
              label: 'GitHub',
              href: 'https://github.com/YusukeIwaki/pianisticism',
            },
          ],
        },
      ],
      copyright: `Copyright © ${new Date().getFullYear()} Pianisticism. Built with Docusaurus.`,
    },
    prism: {
      theme: prismThemes.github,
      darkTheme: prismThemes.dracula,
    },
  } satisfies Preset.ThemeConfig,
};

export default config;
