// Shows the invite code from the link (/join/K7P2QM) and points "Open in Stoic" at the app.
// Codes have six characters without look-alikes (no I, O, 0 or 1); anything else is ignored.
(function () {
  var match = /^\/join\/([A-HJ-NP-Za-hj-np-z2-9]{6})\/?$/.exec(window.location.pathname);
  if (!match) return;
  var code = match[1].toUpperCase();
  document.getElementById('code').textContent = code.slice(0, 3) + ' ' + code.slice(3);
  document.getElementById('code-card').hidden = false;
  // Chrome on Android opens Stoic with this link when it's installed (when the plain link stayed in the browser).
  document.getElementById('open').href =
    'intent://stoic-9a515.web.app/join/' + code + '#Intent;scheme=https;package=com.ayan.keepup;end';
})();
