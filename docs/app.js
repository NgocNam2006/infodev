const REPO = 'NgocNam2006/infodev';
const RELEASES_API = `https://api.github.com/repos/${REPO}/releases`;

function formatBytes(bytes) {
  if (!bytes || bytes <= 0) return '--';
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(2)} MB`;
}

function formatDate(iso) {
  if (!iso) return '';
  return new Date(iso).toLocaleDateString('vi-VN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  });
}

function esc(s) {
  return String(s ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function inlineMd(s) {
  let out = esc(s);
  out = out.replace(/`([^`]+)`/g, '<code>$1</code>');
  out = out.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
  out = out.replace(/\[([^\]]+)\]\((https?:\/\/[^)]+)\)/g, '<a href="$2" target="_blank" rel="noopener">$1</a>');
  out = out.replace(/(^|[\s(])(https?:\/\/[^\s<)]+)/g, '$1<a href="$2" target="_blank" rel="noopener">$2</a>');
  return out;
}

function renderMarkdown(md) {
  if (!md || !md.trim()) return '<p>Không có ghi chú phát hành kèm theo.</p>';
  const lines = md.replace(/\r/g, '').split('\n');
  let html = '';
  let inUl = false;
  for (const raw of lines) {
    const line = raw.trim();
    if (!line) {
      if (inUl) {
        html += '</ul>';
        inUl = false;
      }
      continue;
    }
    if (line.startsWith('### ')) {
      if (inUl) { html += '</ul>'; inUl = false; }
      html += `<h3>${inlineMd(line.slice(4))}</h3>`;
    } else if (line.startsWith('## ')) {
      if (inUl) { html += '</ul>'; inUl = false; }
      html += `<h2>${inlineMd(line.slice(3))}</h2>`;
    } else if (line.startsWith('# ')) {
      if (inUl) { html += '</ul>'; inUl = false; }
      html += `<h1>${inlineMd(line.slice(2))}</h1>`;
    } else if (/^[-*]\s+/.test(line) || /^\d+\.\s+/.test(line)) {
      if (!inUl) { html += '<ul>'; inUl = true; }
      html += `<li>${inlineMd(line.replace(/^([-*]|\d+\.)\s+/, ''))}</li>`;
    } else {
      if (inUl) { html += '</ul>'; inUl = false; }
      html += `<p>${inlineMd(line)}</p>`;
    }
  }
  if (inUl) html += '</ul>';
  return html;
}

function initThemeToggle() {
  const root = document.documentElement;
  const btn = document.getElementById('themeToggle');
  if (!btn) return;
  const saved = localStorage.getItem('infodev_theme');
  const initial = saved || (window.matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark');

  function applyTheme(theme) {
    root.setAttribute('data-theme', theme);
    btn.textContent = theme === 'dark' ? 'Giao diện: Tối' : 'Giao diện: Sáng';
    localStorage.setItem('infodev_theme', theme);
  }

  applyTheme(initial);
  btn.addEventListener('click', () => {
    const next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
    applyTheme(next);
  });
}

async function loadReleases() {
  const listEl = document.getElementById('releases-list');
  const navVer = document.getElementById('nav-version');
  const mockupVer = document.getElementById('mockup-ver');
  const heroPill = document.getElementById('hero-release-pill');
  const dlBtn = document.getElementById('primary-download-btn');
  const dlText = document.getElementById('primary-download-text');
  const dlMeta = document.getElementById('primary-download-meta');
  const statVer = document.getElementById('stat-version');
  const statSize = document.getElementById('stat-size');
  const statDownloads = document.getElementById('stat-downloads');

  try {
    const res = await fetch(RELEASES_API, {
      headers: { Accept: 'application/vnd.github+json' }
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const releases = await res.json();

    if (!Array.isArray(releases) || releases.length === 0) {
      throw new Error('Chưa có bản phát hành nào.');
    }

    const latest = releases.find((r) => !r.prerelease && !r.draft) || releases[0];
    const latestApk = (latest.assets || []).find((a) => a.name.endsWith('.apk')) || (latest.assets || [])[0];
    const latestSha = (latest.assets || []).find((a) => a.name.endsWith('.sha256'));
    const totalDownloads = releases.reduce(
      (sum, r) => sum + (r.assets || []).reduce((s, a) => s + (a.download_count || 0), 0),
      0
    );

    navVer.textContent = latest.tag_name;
    mockupVer.textContent = latest.tag_name;
    heroPill.textContent = `${latest.prerelease ? 'Beta' : 'Official Release'} • ${latest.tag_name} (${formatDate(latest.published_at)})`;

    statVer.textContent = latest.tag_name;
    statSize.textContent = latestApk ? formatBytes(latestApk.size) : '--';
    statDownloads.textContent = totalDownloads.toLocaleString('vi-VN');

    if (latestApk) {
      dlBtn.href = latestApk.browser_download_url;
      dlText.textContent = `Tải ${latestApk.name}`;
      dlMeta.textContent = `${latest.tag_name} • ${formatBytes(latestApk.size)} • Ký Keystore`;
    } else {
      dlBtn.href = latest.html_url;
      dlText.textContent = `Mở trang tải ${latest.tag_name}`;
      dlMeta.textContent = 'GitHub Releases';
    }

    listEl.innerHTML = '';

    // Featured Latest Release Box (FireBrowser style + safe Markdown notes)
    const featured = document.createElement('div');
    featured.className = 'release-box';
    const latestIsOfficial = !latest.prerelease;
    const latestDlHref = latestApk ? latestApk.browser_download_url : latest.html_url;
    const latestDlLabel = latestApk ? `Tải xuống APK (${formatBytes(latestApk.size)})` : 'Mở GitHub Release';
    const latestDownloads = latestApk ? ` • ${latestApk.download_count} lượt tải` : '';

    featured.innerHTML = `
      <div class="rel-header">
        <div>
          <div class="rel-tag">
            <span>${esc(latest.name || latest.tag_name)}</span>
            <span class="tag-chip ${latestIsOfficial ? '' : 'beta'}">${latestIsOfficial ? 'Mới nhất • Chính thức' : 'Mới nhất • Beta'}</span>
          </div>
          <div class="rel-meta">
            <span>Tag: <code>${esc(latest.tag_name)}</code></span>
            <span>Phát hành: ${esc(formatDate(latest.published_at))}${esc(latestDownloads)}</span>
          </div>
        </div>
        <div class="rel-actions">
          <a href="${esc(latestDlHref)}" class="release-download primary">${esc(latestDlLabel)}</a>
          ${latestSha ? `<a href="${esc(latestSha.browser_download_url)}" class="release-download" target="_blank" rel="noopener">SHA-256</a>` : ''}
          <a href="${esc(latest.html_url)}" target="_blank" rel="noopener" class="release-download">Xem trên GitHub</a>
        </div>
      </div>
      <div class="notes">${renderMarkdown(latest.body)}</div>
    `;
    listEl.appendChild(featured);

    // Previous releases list
    const older = releases.filter((r) => r.id !== latest.id);
    if (older.length > 0) {
      const histLabel = document.createElement('div');
      histLabel.className = 'history-heading';
      histLabel.textContent = `Các phiên bản trước (${older.length})`;
      listEl.appendChild(histLabel);

      older.forEach((rel) => {
        const apk = (rel.assets || []).find((a) => a.name.endsWith('.apk'));
        const isOfficial = !rel.prerelease;
        const card = document.createElement('div');
        card.className = 'release-card';

        const dlHref = apk ? apk.browser_download_url : rel.html_url;
        const dlLabel = apk ? `Tải APK (${formatBytes(apk.size)})` : 'Xem trên GitHub';
        const countText = apk ? ` • ${apk.download_count} lượt tải` : '';

        card.innerHTML = `
          <div class="release-info">
            <h3>
              <span>${esc(rel.name || rel.tag_name)}</span>
              <span class="tag-chip ${isOfficial ? '' : 'beta'}">${isOfficial ? 'Chính thức' : 'Beta'}</span>
            </h3>
            <div class="release-meta">
              Tag: <code>${esc(rel.tag_name)}</code> • Phát hành: ${esc(formatDate(rel.published_at))}${esc(countText)}
            </div>
          </div>
          <a href="${esc(dlHref)}" class="release-download">${esc(dlLabel)}</a>
        `;
        listEl.appendChild(card);
      });
    }
  } catch (err) {
    navVer.textContent = 'Releases';
    heroPill.textContent = 'Kiểm tra trực tiếp trên GitHub Releases';
    dlText.textContent = 'Tải APK từ GitHub Releases';
    dlMeta.textContent = `github.com/${REPO}/releases`;
    listEl.innerHTML = `
      <div class="release-loading">
        Không thể kết nối GitHub API lúc này (${esc(err.message)}).
        <br /><br />
        <a href="https://github.com/${REPO}/releases" target="_blank" rel="noopener" class="release-download">
          Mở trang GitHub Releases
        </a>
      </div>
    `;
  }
}

document.addEventListener('DOMContentLoaded', () => {
  initThemeToggle();
  loadReleases();
});
