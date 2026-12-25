// Points "Open in Stoic" at the app for the follow link /follow/K7P2QM (Tier 2 S1).
// There is no code to type: Stoic opens the person's link directly.
// Codes have six characters without look-alikes (no I, O, 0 or 1); anything else is ignored.
(function () {
  var match = /^\/follow\/([A-HJ-NP-Za-hj-np-z2-9]{6})\/?$/.exec(window.location.pathname);
  if (!match) return;
  var code = match[1].toUpperCase();
  // Chrome on Android opens Stoic with this link when it's installed (when the plain link stayed in the browser).
  document.getElementById('open').href =
    'intent://stoic-9a515.web.app/follow/' + code + '#Intent;scheme=https;package=com.ayan.keepup;end';
})();
