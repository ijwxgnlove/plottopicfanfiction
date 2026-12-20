self.addEventListener('install', (event) => {
  event.waitUntil(self.skipWaiting());
});

self.addEventListener('activate', (event) => {
  event.waitUntil(self.clients.claim());
});

self.addEventListener('message', (event) => {
  if (event.data === 'ptf-web-push-ready') event.ports[0]?.postMessage(true);
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const path = event.notification.data?.path;
  if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) return;
  const base = new URL(self.registration.scope);
  const target = new URL(path.startsWith(base.pathname) ? path : path.slice(1), base);
  if (target.origin !== base.origin || !target.pathname.startsWith(base.pathname)) return;

  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    const existing = windows.find((client) => client.url === target.href);
    if (existing) return existing.focus();
    return self.clients.openWindow(target.href);
  })());
});

self.addEventListener('push', (event) => {
  let data;
  try { data = event.data?.json(); } catch { data = null; }
  const tag = data?.tag;
  if (typeof tag !== 'string' ||
      !/^(ptf-web-push-test|(dm|channel|chapter):[\w-]{1,128}:[\w-]{1,128}|(follow|post):[\w-]{1,128})$/.test(tag)) return;
  const [kind, id] = tag.split(':');
  const descriptions = {
    'ptf-web-push-test': 'Thông báo thử Web Push từ PTF.',
    dm: 'Bà có tin nhắn riêng mới trên PTF.',
    channel: 'Kênh của bà có tin nhắn mới trên PTF.',
    follow: 'Bà có lượt theo dõi mới trên PTF.',
    post: 'Tác giả bà theo dõi vừa đăng bài mới.',
    chapter: 'Tác giả bà theo dõi vừa đăng chương mới.',
  };
  const path = kind === 'dm' || kind === 'channel' ? '/tinnhan?' + kind + '=' + encodeURIComponent(id)
    : kind === 'post' ? '/diendan/' + encodeURIComponent(id)
    : kind === 'chapter' ? '/fanfic_' + encodeURIComponent(id) + '?id=' + encodeURIComponent(id)
    : '/diendan';
  event.waitUntil(self.registration.showNotification('Plot Topic Fanfiction', {
    tag,
    body: descriptions[kind],
    icon: new URL('ptf-192.png', self.registration.scope).href,
    data: { path },
    silent: data.sound === false,
  }));
});
