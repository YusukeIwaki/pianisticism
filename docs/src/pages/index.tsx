import type {ReactNode} from 'react';
import clsx from 'clsx';
import Link from '@docusaurus/Link';
import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import Layout from '@theme/Layout';
import Heading from '@theme/Heading';

import styles from './index.module.css';

const PILLARS = [
  {
    title: '現状観測',
    description:
      'マイクでピアノ演奏を聴き取り、タイミングや強弱などの特徴量へ変換します。',
  },
  {
    title: 'ギャップ分析',
    description:
      '崩れ・音楽性・工夫の余地（改善要求点）を先生の言葉で分類し、目標と現状の差分を明らかにします。',
  },
  {
    title: '対話レッスン',
    description:
      '音声中心の対話で練習メニューを提示し、ギャップを埋めながら計画を更新します。',
  },
];

function HomepageHeader() {
  const {siteConfig} = useDocusaurusContext();
  return (
    <header className={clsx('hero hero--primary', styles.heroBanner)}>
      <div className="container">
        <Heading as="h1" className="hero__title">
          {siteConfig.title}
        </Heading>
        <p className="hero__subtitle">{siteConfig.tagline}</p>
        <div className={styles.buttons}>
          <Link
            className="button button--secondary button--lg"
            to="/docs/intro">
            設計ドキュメントを読む
          </Link>
        </div>
      </div>
    </header>
  );
}

function HomepagePillars(): ReactNode {
  return (
    <section className={styles.pillars}>
      <div className="container">
        <div className="row">
          {PILLARS.map((pillar) => (
            <div key={pillar.title} className="col col--4">
              <div className="text--center padding-horiz--md">
                <Heading as="h3">{pillar.title}</Heading>
                <p>{pillar.description}</p>
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}

export default function Home(): ReactNode {
  const {siteConfig} = useDocusaurusContext();
  return (
    <Layout
      title={siteConfig.title}
      description="目標と現状のギャップを埋めるAIピアノレッスン Pianisticism の設計ドキュメント">
      <HomepageHeader />
      <main>
        <HomepagePillars />
      </main>
    </Layout>
  );
}
