// PTF continuation: isolated additions based on deployed player-77.
// The author-entered field belongs to an individual episode, never the series.

export function validYoutubeUrl(candidate) {
  if (typeof candidate !== "string" || !candidate.trim() || candidate.length > 2048) return null;
  try {
    const url = new URL(candidate.trim());
    if (url.protocol !== "https:" || url.username || url.password || url.port) return null;
    const host = url.hostname.toLowerCase();
    const validId = (id) => /^[A-Za-z0-9_-]{11}$/.test(id || "");
    if (host === "youtu.be") return /^\/[A-Za-z0-9_-]{11}\/?$/.test(url.pathname) ? url.href : null;
    if (!["youtube.com", "www.youtube.com", "m.youtube.com"].includes(host)) return null;
    const path = url.pathname.split("/");
    if (url.pathname === "/watch" && validId(url.searchParams.get("v"))) return url.href;
    if (["shorts", "live"].includes(path[1]) && validId(path[2]) && (path.length === 3 || path.length === 4 && !path[3])) return url.href;
    return null;
  } catch { return null; }
}

export function episodeYoutubeUrl(episode) {
  return episode?.locked ? null : validYoutubeUrl(episode?.youtubeUrl);
}

// Check the specific Cloudflare Pages worker capability before writes with a
// nonempty new link or removal of an existing one. Never report a successful
// link save against an older worker that silently ignores unknown fields.
export async function requireYoutubeBackend77() {
  let ready = false;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 6000);
  try {
    const response = await fetch("https://ptf-night-links.anngnuye.workers.dev/health", {
      method: "GET", cache: "no-store", credentials: "omit", signal: controller.signal
    });
    ready = response.ok && (await response.json()).nightYoutube78 === true;
  } catch {} finally { clearTimeout(timer); }
  if (!ready) throw new Error("Máy chủ chưa hỗ trợ lưu liên kết YouTube. Chưa đăng hoặc sửa tập; dữ liệu biểu mẫu vẫn được giữ.");
}

export async function getYoutube78(request, episode) {
  if (!episode?.id || !episode.videoId || episode.locked) return "";
  const info = await request({action:"nightYoutube78", method:"read", id:episode.id});
  return validYoutubeUrl(info?.youtubeUrl) || "";
}

export function PTFYoutubeField77({ react: React, value, onChange, disabled }) {
  const h = React.createElement;
  const id = React.useId();
  const invalid = !!value.trim() && !validYoutubeUrl(value);
  return h("div", { className: "space-y-2 ptf-youtube-field77" },
    h("label", { htmlFor: id, className: "block font-semibold" }, "Liên kết YouTube (không bắt buộc)"),
    h("input", {
      id, type: "url", inputMode: "url", autoComplete: "off", spellCheck: false,
      className: "block w-full min-w-0 rounded-xl border bg-transparent p-3",
      value, maxLength: 2048, placeholder: "https://youtu.be/…", disabled,
      "aria-invalid": invalid, onChange: event => onChange(event.target.value)
    }),
    h("p", { className: "text-xs leading-5 opacity-75" },
      invalid ? "Hãy nhập liên kết video YouTube hợp lệ (https://www.youtube.com/watch?v=… hoặc https://youtu.be/…)."
              : "Link chỉ áp dụng cho tập này. Để trống nếu không có video trên YouTube.")
  );
}

export function PTFNightNotice77({ react: React, episode, onBack, children, request }) {
  const h = React.createElement;
  const [consent, setConsent] = React.useState(false);
  const heading = React.useId();
  const description = React.useId();
  const show = !consent && !episode.locked && !!episode.videoId;
  const ref = React.useRef(null);
  const [youtube, setYoutube] = React.useState(episodeYoutubeUrl(episode));
  const [loadingLink, setLoadingLink] = React.useState(show && !!request);
  React.useEffect(() => {
    if (!show || !request) return;
    let alive = true;
    getYoutube78(request, episode).then(link => { if(alive) setYoutube(link || episodeYoutubeUrl(episode)); })
      .catch(() => {}).finally(() => { if(alive) setLoadingLink(false); });
    return () => { alive = false; };
  }, [show, episode.id, episode.videoId, request]);

  React.useLayoutEffect(() => {
    if (!show) return;
    const dialog = ref.current;
    if (!dialog) return;
    try {
      if (typeof dialog.showModal === "function" && !dialog.open) dialog.showModal();
      else if (!dialog.open) dialog.setAttribute("open", "");
    } catch {
      dialog.setAttribute("open", "");
    }
    return () => { if (dialog.open && typeof dialog.close === "function") dialog.close(); };
  }, [show]);

  if (!show) return children;

  // No media player is mounted before consent. Locked episodes retain the
  // existing unlock flow; audio-only episodes do not show a video warning.
  return h("dialog", {
    ref,
    className: "ptf-video-warning77",
    "aria-labelledby": heading,
    "aria-describedby": description,
    "aria-modal": true,
    onCancel: event => { event.preventDefault(); onBack(); }
  },
    h("h2", { id: heading }, "Thông báo"),
    h("p", { id: description },
      "Do lỗi đường truyền tín hiệu bị cá mặp cắn cáp, video khi phát đoạn đầu sẽ hơi lâu hoặc khi tua video sẽ có phân đoạn bị gián đoạn, bạn vui lòng thông cảm cho mình nha ⊹˚.♡"),
    h("div", { className: "ptf-video-actions77" },
      h("button", { type: "button", className: "ptf-video-consent77", autoFocus: true, onClick: () => setConsent(true) }, "Đồng ý"),
      h("button", { type: "button", onClick: onBack }, "Quay lại"),
      youtube
        ? h("a", { href: youtube, rel: "noopener noreferrer" }, "YouTube")
        : h("button", { type: "button", disabled: true, title: "Tập này chưa có liên kết YouTube" }, "YouTube")
    ),
    !youtube && h("small", { className: "ptf-video-no-link77" }, loadingLink ? "Đang kiểm tra liên kết YouTube…" : "Tập này chưa có liên kết YouTube.")
  );
}

export function PTFMobileReadme77({ react: React, value, className }) {
  const h = React.createElement;
  const [expanded, setExpanded] = React.useState(false);
  const [canExpand, setCanExpand] = React.useState(false);
  const content = React.useRef(null);
  const id = React.useId();
  React.useLayoutEffect(() => {
    const node = content.current;
    if (!node) return;
    let alive = true;
    const measure = () => { if (alive) setCanExpand(node.scrollHeight > 168); };
    measure();
    let observer;
    if (typeof ResizeObserver === "function") {
      observer = new ResizeObserver(measure);
      observer.observe(node);
    }
    window.addEventListener("resize", measure);
    document.fonts?.ready.then(measure).catch(() => {});
    return () => {
      alive = false;
      observer?.disconnect();
      window.removeEventListener("resize", measure);
    };
  }, [value]);
  return h("div", { className: className + " ptf-readme-preview77", "data-collapsed": String(!expanded && canExpand) },
    h("div", { className: "ptf-readme-frame77", id },
      h("div", { className: "ptf-readme-text77", ref: content }, value)),
    canExpand && h("button", {
      type: "button", className: "ptf-readme-expand77",
      "aria-expanded": expanded, "aria-controls": id,
      onClick: () => setExpanded(previous => !previous)
    }, expanded ? "Thu gọn" : "Xem đầy đủ")
  );
}
