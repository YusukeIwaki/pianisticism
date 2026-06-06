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
    'architecture',
    'improvement-requests',
  ],
};

export default sidebars;
