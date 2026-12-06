const form = document.getElementById("shorten-form");
const urlInput = document.getElementById("original-url");
const submitBtn = document.getElementById("submit-btn");
const errorMsg = document.getElementById("error-msg");

const resultCard = document.getElementById("result-card");
const shortUrlLink = document.getElementById("short-url-link");
const copyBtn = document.getElementById("copy-btn");
const clickCountEl = document.getElementById("click-count");
const refreshStatsBtn = document.getElementById("refresh-stats-btn");

let currentShortCode = null;

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    errorMsg.classList.add("hidden");
    submitBtn.disabled = true;
    submitBtn.textContent = "Shortening...";

    try {
        const response = await fetch("/api/urls", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ originalUrl: urlInput.value.trim() })
        });

        if (!response.ok) {
            throw new Error("Please enter a valid URL starting with http:// or https://");
        }

        const data = await response.json();
        currentShortCode = data.shortCode;

        shortUrlLink.href = data.shortUrl;
        shortUrlLink.textContent = data.shortUrl;
        clickCountEl.textContent = data.clickCount;
        resultCard.classList.remove("hidden");
    } catch (err) {
        errorMsg.textContent = err.message;
        errorMsg.classList.remove("hidden");
    } finally {
        submitBtn.disabled = false;
        submitBtn.textContent = "Shorten";
    }
});

copyBtn.addEventListener("click", async () => {
    await navigator.clipboard.writeText(shortUrlLink.textContent);
    copyBtn.textContent = "Copied!";
    setTimeout(() => {
        copyBtn.textContent = "Copy";
    }, 1500);
});

refreshStatsBtn.addEventListener("click", async () => {
    if (!currentShortCode) return;

    const response = await fetch(`/api/urls/${currentShortCode}/stats`);
    if (response.ok) {
        const data = await response.json();
        clickCountEl.textContent = data.clickCount;
    }
});