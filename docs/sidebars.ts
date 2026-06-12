import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

/**
 * Pianisticism 設計ドキュメントのサイドバー定義。
 * 概要 → ユースケース群 → アーキテクチャ → 指摘観点カタログ の順で読む。
 */
const sidebars: SidebarsConfig = {
  docsSidebar: [
    'intro',
    {
      type: 'category',
      label: 'ユースケース',
      collapsed: false,
      items: [
        'usecases/setup',
        'usecases/planning',
        'usecases/daily-practice',
        'usecases/lesson',
      ],
    },
    {
      type: 'category',
      label: 'アーキテクチャとモック設計',
      collapsed: false,
      link: {
        type: 'doc',
        id: 'architecture/index',
      },
      items: [
        'architecture/lesson-ai-io',
        'architecture/listening-and-ml',
        'architecture/mock-design',
      ],
    },
    'improvement-requests',
  ],
};

export default sidebars;
