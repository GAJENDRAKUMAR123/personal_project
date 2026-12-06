const tableBody = document.getElementById("urls-table-body");
const searchInput = document.getElementById("search-input");
const refreshBtn = document.getElementById("refresh-btn");
const totalLinksEl = document.getElementById("total-links");
const totalClicksEl = document.getElementById("total-clicks");

let allUrls = [];

async function loadUrls() {
    try {
        const response = await fetch("/api/urls");
        if (!response.ok) throw new Error("Failed to load URLs");
        allUrls = await response.json();
        updateSummary(allUrls);
        renderTable(filterUrls());
    } catch (err) {
        tableBody.innerHTML = `<tr><td colspan="5" class="error">${err.message}</td></tr>`;
    }
}

function updateSummary(urls) {
    totalLinksEl.textContent = urls.length;
    const clicks = urls.reduce((sum, item) => sum + (item.clickCount || 0), 0);
    totalClicksEl.textContent = clicks;
}

function filterUrls() {
    const query = searchInput.value.trim().toLowerCase();
    if (!query) return allUrls;
    return allUrls.filter(item =>
        item.shortCode.toLowerCase().includes(query) ||
        item.originalUrl.toLowerCase().includes(query)
    );
}

function renderTable(urls) {
    if (urls.length === 0) {
        tableBody.innerHTML = `<tr><td colspan="5">No URLs found.</td></tr>`;
        return;
    }

    tableBody.innerHTML = urls.map(item => `
        <tr>
            <td><a href="${item.shortUrl}" target="_blank" rel="noopener noreferrer">${item.shortCode}</a></td>
            <td class="dest-cell" title="${escapeHtml(item.originalUrl)}">${escapeHtml(item.originalUrl)}</td>
            <td><strong>${item.clickCount}</strong></td>
            <td>${formatDate(item.createdAt)}</td>
            <td class="actions">
                <button type="button" class="secondary-btn btn-sm" onclick="copyShortUrl('${item.shortUrl}', this)">Copy</button>
                <button type="button" class="danger-btn btn-sm" onclick="deleteShortUrl('${item.shortCode}')">Delete</button>
            </td>
        </tr>
    `).join("");
}

async function copyShortUrl(shortUrl, btn) {
    await navigator.clipboard.writeText(shortUrl);
    const originalText = btn.textContent;
    btn.textContent = "Copied!";
    setTimeout(() => { btn.textContent = originalText; }, 1200);
}

async function deleteShortUrl(shortCode) {
    if (!confirm(`Delete short link "${shortCode}" from PostgreSQL and Redis?`)) return;

    const response = await fetch(`/api/urls/${shortCode}`, { method: "DELETE" });
    if (response.ok) {
        await loadUrls();
    } else {
        alert("Failed to delete short link.");
    }
}

function formatDate(isoString) {
    if (!isoString) return "-";
    return new Date(isoString).toLocaleString();
}

function escapeHtml(str) {
    return str.replace(/[&<>"']/g, char => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    }[char]));
}

searchInput.addEventListener("input", () => renderTable(filterUrls()));
refreshBtn.addEventListener("click", loadUrls);

loadUrls();