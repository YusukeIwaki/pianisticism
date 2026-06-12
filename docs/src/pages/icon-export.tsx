import type {ReactNode} from 'react';
import Layout from '@theme/Layout';
import Heading from '@theme/Heading';

import AppIconA1 from '../components/AppIconA1';
import styles from './icon-export.module.css';

const COLORS = [
  ['Background', '#DCEFE8'],
  ['Tonal surface', '#2F6F6A'],
  ['Keys / note', '#FFFAF0'],
  ['Ink', '#17202C'],
  ['Accent', '#CF5B50'],
  ['Halo', '#F3CF69'],
];

function Downloads(): ReactNode {
  return (
    <div className={styles.downloads}>
      <a className={styles.downloadLink} href="/img/logo.svg" download>
        SVG
        <span>logo.svg</span>
      </a>
      <a className={styles.downloadLink} href="/img/app-icon-a1.png" download>
        PNG
        <span>512px</span>
      </a>
      <a className={styles.downloadLink} href="/img/favicon.ico" download>
        ICO
        <span>favicon</span>
      </a>
    </div>
  );
}

function ColorSwatches(): ReactNode {
  return (
    <div className={styles.swatches}>
      {COLORS.map(([label, color]) => (
        <div key={label} className={styles.swatch}>
          <span
            className={styles.swatchColor}
            style={{backgroundColor: color}}
            aria-hidden="true"
          />
          <span>
            {label}: <code>{color}</code>
          </span>
        </div>
      ))}
    </div>
  );
}

function SizeStrip(): ReactNode {
  return (
    <div className={styles.sizeStrip}>
      {[96, 64, 48, 32].map((size) => (
        <div key={size} className={styles.sizeItem}>
          <AppIconA1 size={size} />
          <span>{size}px</span>
        </div>
      ))}
    </div>
  );
}

export default function IconExport(): ReactNode {
  return (
    <Layout
      title="アイコン切り出し"
      description="Pianisticism A1 app icon export page">
      <main className={styles.page}>
        <div className="container">
          <header className={styles.header}>
            <Heading as="h1" className={styles.title}>
              アイコン切り出し
            </Heading>
            <p className={styles.lead}>
              A1の「レッスンブック + 横長鍵盤」だけをReactコンポーネントとして描画するページです。
              Docusaurusのnavbarロゴとfaviconも同じ図形に揃えています。
            </p>
          </header>

          <div className={styles.grid}>
            <section className={`${styles.panel} ${styles.previewPanel}`}>
              <div className={styles.exportFrame}>
                <AppIconA1 className={styles.icon} size="100%" />
              </div>
            </section>

            <aside className={`${styles.panel} ${styles.sidebar}`}>
              <Heading as="h2" className={styles.sectionTitle}>
                Export
              </Heading>
              <p className={styles.copy}>
                SVGはReactコンポーネントと同じパス、PNG/ICOはDocusaurus用に生成した静的アセットです。
              </p>
              <Downloads />

              <Heading as="h2" className={styles.sectionTitle}>
                Preview Sizes
              </Heading>
              <SizeStrip />

              <Heading as="h2" className={styles.sectionTitle}>
                Colors
              </Heading>
              <ColorSwatches />
            </aside>
          </div>
        </div>
      </main>
    </Layout>
  );
}
