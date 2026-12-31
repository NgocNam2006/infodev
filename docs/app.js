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

    // Prefer latest official release, fallback to newest release
    const latest = releases.find((r) => !r.prerelease && !r.draft) || releases[0];
    const latestApk = (latest.assets || []).find((a) => a.name.endsWith('.apk')) || (latest.assets || [])[0];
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
    releases.forEach((rel, index) => {
      const apk = (rel.assets || []).find((a) => a.name.endsWith('.apk'));
      const isOfficial = !rel.prerelease;
      const card = document.createElement('div');
      card.className = `release-card ${index === 0 ? 'is-latest' : ''}`;

      const badgeClass = isOfficial ? 'tag-official' : 'tag-beta';
      const badgeText = isOfficial ? 'Chính thức' : 'Beta';
      const dlHref = apk ? apk.browser_download_url : rel.html_url;
      const dlLabel = apk ? `Tải APK (${formatBytes(apk.size)})` : 'Xem trên GitHub';
      const countText = apk ? ` • ${apk.download_count} lượt tải` : '';

      card.innerHTML = `
        <div class="release-info">
          <h3>
            <span>${rel.name || rel.tag_name}</span>
            <span class="tag-pill ${badgeClass}">${badgeText}</span>
          </h3>
          <div class="release-meta">
            Tag: <code>${rel.tag_name}</code> • Phát hành: ${formatDate(rel.published_at)}${countText}
          </div>
        </div>
        <a href="${dlHref}" class="release-download">${dlLabel}</a>
      `;
      listEl.appendChild(card);
    });
  } catch (err) {
    navVer.textContent = 'Releases';
    heroPill.textContent = 'Kiểm tra trực tiếp trên GitHub Releases';
    dlText.textContent = 'Tải APK từ GitHub Releases';
    dlMeta.textContent = `github.com/${REPO}/releases`;
    listEl.innerHTML = `
      <div class="release-loading">
        Không thể kết nối GitHub API lúc này (${err.message}).
        <br /><br />
        <a href="https://github.com/${REPO}/releases" target="_blank" rel="noopener" class="release-download">
          Mở trang GitHub Releases
        </a>
      </div>
    `;
  }
}

document.addEventListener('DOMContentLoaded', loadReleases);
