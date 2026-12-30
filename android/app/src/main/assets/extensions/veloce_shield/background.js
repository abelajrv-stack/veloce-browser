"use strict";

let adBlockEnabled = true;
let enabledPacks = new Set(["ads", "privacy", "annoyances"]);
let customBlockDomains = new Set();
let allowDomains = new Set();
let customUrlPatterns = [];

const PACK_ADS_DOMAINS = new Set([
  "doubleclick.net",
  "googlesyndication.com",
  "googleadservices.com",
  "googletagservices.com",
  "adservice.google.com",
  "pagead2.googlesyndication.com",
  "amazon-adsystem.com",
  "adnxs.com",
  "adsrvr.org",
  "criteo.com",
  "criteo.net",
  "taboola.com",
  "outbrain.com",
  "pubmatic.com",
  "rubiconproject.com",
  "openx.net",
  "casalemedia.com",
  "indexww.com",
  "smartadserver.com",
  "moatads.com",
  "doubleverify.com",
  "adsafeprotected.com",
  "popads.net",
  "popcash.net",
  "propellerads.com",
  "exoclick.com",
  "juicyads.com",
  "trafficjunky.net",
  "mgid.com",
  "revcontent.com",
  "zedo.com",
  "adform.net",
  "adroll.com",
  "adcolony.com",
  "unityads.unity3d.com",
  "applovin.com",
  "chartboost.com",
  "sharethrough.com",
  "teads.tv",
  "33across.com",
  "triplelift.com",
  "spotxchange.com",
  "yieldmo.com",
  "mediavine.com",
  "adthrive.com",
  "ezoic.net"
]);

const PACK_PRIVACY_DOMAINS = new Set([
  "google-analytics.com",
  "googletagmanager.com",
  "scorecardresearch.com",
  "quantserve.com",
  "hotjar.com",
  "mixpanel.com",
  "segment.io",
  "segment.com",
  "amplitude.com",
  "fullstory.com",
  "mouseflow.com",
  "crazyegg.com",
  "clarity.ms",
  "bat.bing.com",
  "branch.io",
  "appsflyer.com",
  "adjust.com",
  "newrelic.com",
  "bam.nr-data.net",
  "bugsnag.com",
  "omtrdc.net",
  "demdex.net",
  "krxd.net",
  "bluekai.com"
]);

const PACK_SOCIAL_DOMAINS = new Set([
  "connect.facebook.net",
  "pixel.facebook.com",
  "analytics.tiktok.com",
  "ads-twitter.com",
  "static.ads-twitter.com",
  "platform.twitter.com",
  "platform.linkedin.com",
  "snap.licdn.com",
  "ct.pinterest.com"
]);

const PACK_ADS_PATTERNS = [
  /\/pagead\//i,
  /\/adserver\//i,
  /\/popunder/i,
  /\/prebid(\.min)?\.js/i,
  /\/adsbygoogle\.js/i,
  /\/gpt\.js/i
];

const PACK_PRIVACY_PATTERNS = [
  /\/fbevents\.js/i,
  /\/gtag\/js/i,
  /\/analytics\.js/i
];

let nativePort = null;

function connectNative() {
  try {
    nativePort = browser.runtime.connectNative("veloce_shield");
    nativePort.onMessage.addListener((msg) => {
      if (!msg) return;
      if (msg.type === "config") {
        if (typeof msg.adBlockEnabled === "boolean") {
          adBlockEnabled = msg.adBlockEnabled;
        }
        if (Array.isArray(msg.enabledPacks)) {
          enabledPacks = new Set(msg.enabledPacks);
        }
        if (Array.isArray(msg.customBlockDomains)) {
          customBlockDomains = new Set(msg.customBlockDomains.map((d) => String(d).toLowerCase()));
        }
        if (Array.isArray(msg.allowDomains)) {
          allowDomains = new Set(msg.allowDomains.map((d) => String(d).toLowerCase()));
        }
        if (Array.isArray(msg.customUrlPatterns)) {
          customUrlPatterns = msg.customUrlPatterns.map((p) => String(p).toLowerCase());
        }
      }
    });
    nativePort.onDisconnect.addListener(() => {
      nativePort = null;
      setTimeout(connectNative, 3000);
    });
    nativePort.postMessage({ type: "ready" });
  } catch (_e) {}
}

function matchesDomainSet(hostname, domainSet) {
  if (!hostname || domainSet.size === 0) return false;
  const lower = hostname.toLowerCase();
  if (domainSet.has(lower)) return true;
  const parts = lower.split(".");
  for (let i = 1; i < parts.length - 1; i++) {
    if (domainSet.has(parts.slice(i).join("."))) return true;
  }
  return false;
}

function extractHostname(rawUrl) {
  if (!rawUrl) return "";
  try {
    return new URL(rawUrl).hostname.toLowerCase().replace(/^www\./, "");
  } catch (_e) {
    return "";
  }
}

function shouldBlockRequest(details) {
  const pageHost = extractHostname(details.documentUrl || details.originUrl);
  if (pageHost && matchesDomainSet(pageHost, allowDomains)) {
    return null;
  }

  const reqHost = extractHostname(details.url);
  if (!reqHost) return null;
  if (matchesDomainSet(reqHost, allowDomains)) {
    return null;
  }

  if (matchesDomainSet(reqHost, customBlockDomains)) return reqHost;
  if (enabledPacks.has("ads") && matchesDomainSet(reqHost, PACK_ADS_DOMAINS)) return reqHost;
  if (enabledPacks.has("privacy") && matchesDomainSet(reqHost, PACK_PRIVACY_DOMAINS)) return reqHost;
  if (enabledPacks.has("social") && matchesDomainSet(reqHost, PACK_SOCIAL_DOMAINS)) return reqHost;

  const lowerUrl = details.url.toLowerCase();
  for (const pat of customUrlPatterns) {
    if (pat && lowerUrl.includes(pat)) return reqHost;
  }
  if (enabledPacks.has("ads")) {
    for (const rx of PACK_ADS_PATTERNS) {
      if (rx.test(details.url)) return reqHost;
    }
  }
  if (enabledPacks.has("privacy")) {
    for (const rx of PACK_PRIVACY_PATTERNS) {
      if (rx.test(details.url)) return reqHost;
    }
  }
  return null;
}

browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (!adBlockEnabled) return {};
    if (details.type === "main_frame") return {};

    const blockedDomain = shouldBlockRequest(details);
    if (blockedDomain) {
      try {
        if (nativePort) {
          nativePort.postMessage({ type: "adBlocked", domain: blockedDomain });
        }
      } catch (_e) {}
      return { cancel: true };
    }
    return {};
  },
  {
    urls: ["<all_urls>"],
    types: [
      "script",
      "image",
      "xmlhttprequest",
      "sub_frame",
      "beacon",
      "ping",
      "object",
      "media",
      "other"
    ]
  },
  ["blocking"]
);

connectNative();
