package com.example.core.webview

import org.json.JSONArray
import org.json.JSONObject

object DomAutomationScripts {

  private fun jsonArrayOf(items: List<String>): String = JSONArray(items).toString()

  fun buildFindElementScript(targets: List<String>): String {
    val arr = jsonArrayOf(targets)
    return """
      (function() {
        var targetList = $arr;
        function queryDeep(sel) {
          var out = [];
          function visit(root) {
            if (!root || typeof root.querySelectorAll !== 'function') return;
            try { out.push.apply(out, Array.from(root.querySelectorAll(sel))); } catch (e) { return; }
            var all = root.querySelectorAll('*');
            for (var i = 0; i < all.length; i++) {
              if (all[i] && all[i].shadowRoot) visit(all[i].shadowRoot);
            }
          }
          visit(document);
          return out;
        }
        function isVisible(node) {
          if (!node) return false;
          if (node.closest && node.closest('[aria-hidden="true"], [inert]')) return false;
          var cur = node;
          while (cur && cur.nodeType === 1) {
            var style = window.getComputedStyle(cur);
            if (style.display === 'none' || style.visibility === 'hidden' || style.visibility === 'collapse' || style.opacity === '0') return false;
            cur = cur.parentElement;
          }
          var rect = node.getBoundingClientRect();
          return rect && rect.width >= 2 && rect.height >= 2;
        }
        function getLabel(node) {
          return ((node.innerText || node.textContent || node.value || node.getAttribute('aria-label') || '') + '')
            .replace(/\s+/g, ' ').trim().toLowerCase();
        }
        for (var i = 0; i < targetList.length; i++) {
          var target = targetList[i];
          if (!target) continue;
          try {
            var matched = queryDeep(target).find(isVisible);
            if (matched) return target;
          } catch (e) {}
          var needle = String(target).replace(/\s+/g, ' ').trim().toLowerCase();
          if (!needle) continue;
          var inter = queryDeep('a, button, [role="button"], [role="link"], [role="radio"], [role="option"], [role="menuitem"], input[type="button"], input[type="submit"], [tabindex="0"]').filter(isVisible);
          if (inter.some(function(n) { return getLabel(n) === needle || getLabel(n).includes(needle); })) {
            return target;
          }
          var txtNodes = queryDeep('h1, h2, h3, h4, p, span, label, div').filter(isVisible);
          if (txtNodes.some(function(n) { return getLabel(n) === needle || getLabel(n).includes(needle); })) {
            return target;
          }
        }
        return null;
      })();
    """.trimIndent()
  }

  fun buildClickElementScript(targets: List<String>): String {
    val arr = jsonArrayOf(targets)
    return """
      (function() {
        var targetList = $arr;
        function queryDeep(sel) {
          var out = [];
          function visit(root) {
            if (!root || typeof root.querySelectorAll !== 'function') return;
            try { out.push.apply(out, Array.from(root.querySelectorAll(sel))); } catch (e) { return; }
            var all = root.querySelectorAll('*');
            for (var i = 0; i < all.length; i++) {
              if (all[i] && all[i].shadowRoot) visit(all[i].shadowRoot);
            }
          }
          visit(document);
          return out;
        }
        function isVisible(node) {
          if (!node) return false;
          if (node.closest && node.closest('[aria-hidden="true"], [inert]')) return false;
          var cur = node;
          while (cur && cur.nodeType === 1) {
            var style = window.getComputedStyle(cur);
            if (style.display === 'none' || style.visibility === 'hidden' || style.visibility === 'collapse' || style.opacity === '0') return false;
            cur = cur.parentElement;
          }
          var rect = node.getBoundingClientRect();
          return rect && rect.width >= 2 && rect.height >= 2;
        }
        function isEnabled(node) {
          return !node.disabled && node.getAttribute('aria-disabled') !== 'true';
        }
        function getLabel(node) {
          return ((node.innerText || node.textContent || node.value || node.getAttribute('aria-label') || '') + '')
            .replace(/\s+/g, ' ').trim().toLowerCase();
        }
        var interactiveQuery = 'a, button, [role="button"], [role="link"], [role="radio"], [role="option"], [role="menuitem"], [aria-haspopup], input[type="button"], input[type="submit"], [tabindex="0"]';
        var el = null;

        for (var i = 0; i < targetList.length; i++) {
          var target = targetList[i];
          if (!target) continue;
          try {
            var selMatch = queryDeep(target).find(function(n) { return isVisible(n) && isEnabled(n); });
            if (selMatch) { el = selMatch; break; }
          } catch (e) {}

          var needle = String(target).replace(/\s+/g, ' ').trim().toLowerCase();
          if (!needle) continue;
          var inter = queryDeep(interactiveQuery).filter(function(n) { return isVisible(n) && isEnabled(n); });
          el = inter.find(function(n) { return getLabel(n) === needle; }) ||
               inter.find(function(n) { return getLabel(n).includes(needle); });
          if (el) break;

          var fallback = queryDeep('span, div, label, p').filter(isVisible);
          var fMatch = fallback.find(function(n) { return getLabel(n) === needle; }) ||
                       fallback.find(function(n) { return getLabel(n).includes(needle); });
          if (fMatch) {
            el = fMatch.closest(interactiveQuery) || fMatch;
            break;
          }
        }

        if (!el) return JSON.stringify({ ok: false, error: 'Clickable not found' });
        var clickable = el.closest(interactiveQuery) || el;
        var anchor = clickable.tagName === 'A' ? clickable : (clickable.closest && clickable.closest('a'));
        if (anchor && anchor.getAttribute('target') === '_blank') {
          anchor.setAttribute('target', '_self');
        }
        if (typeof clickable.scrollIntoView === 'function') {
          clickable.scrollIntoView({ block: 'center', behavior: 'instant' });
        }
        if (typeof clickable.focus === 'function') clickable.focus();
        var rect = clickable.getBoundingClientRect();
        var cx = rect.left + rect.width / 2;
        var cy = rect.top + rect.height / 2;
        var init = { bubbles: true, cancelable: true, composed: true, view: window, clientX: cx, clientY: cy, button: 0 };
        try { clickable.dispatchEvent(new PointerEvent('pointerdown', init)); } catch (e) {}
        clickable.dispatchEvent(new MouseEvent('mousedown', init));
        try { clickable.dispatchEvent(new PointerEvent('pointerup', init)); } catch (e) {}
        clickable.dispatchEvent(new MouseEvent('mouseup', init));
        clickable.click();
        return JSON.stringify({
          ok: true,
          tag: clickable.tagName,
          text: (clickable.innerText || clickable.textContent || '').trim().slice(0, 60),
          href: (anchor && anchor.href) || clickable.href || ''
        });
      })();
    """.trimIndent()
  }

  fun buildFillInputScript(selectors: List<String>, value: String): String {
    val arr = jsonArrayOf(selectors)
    val quotedVal = JSONObject.quote(value)
    return """
      (function() {
        var selectors = $arr;
        var val = $quotedVal;
        function queryDeep(sel) {
          var out = [];
          function visit(root) {
            if (!root || typeof root.querySelectorAll !== 'function') return;
            try { out.push.apply(out, Array.from(root.querySelectorAll(sel))); } catch (e) { return; }
            var all = root.querySelectorAll('*');
            for (var i = 0; i < all.length; i++) {
              if (all[i] && all[i].shadowRoot) visit(all[i].shadowRoot);
            }
          }
          visit(document);
          return out;
        }
        function isVisible(node) {
          if (!node) return false;
          if (node.closest && node.closest('[aria-hidden="true"]')) return false;
          var cur = node;
          while (cur && cur.nodeType === 1) {
            var style = window.getComputedStyle(cur);
            if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') return false;
            cur = cur.parentElement;
          }
          var r = node.getBoundingClientRect();
          return r && r.width > 0 && r.height > 0;
        }

        var el = null;
        for (var i = 0; i < selectors.length; i++) {
          try {
            var found = queryDeep(selectors[i]).find(function(n) { return isVisible(n) && !n.disabled && !n.readOnly; });
            if (found) { el = found; break; }
          } catch (e) {}
        }
        if (!el) return JSON.stringify({ ok: false, error: 'Input not found' });

        if (typeof el.scrollIntoView === 'function') el.scrollIntoView({ block: 'center', behavior: 'instant' });
        el.focus();
        try { el.click(); } catch (e) {}
        var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
        var setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;
        function resetTracker(node) {
          try { if (node._valueTracker && typeof node._valueTracker.setValue === 'function') node._valueTracker.setValue('__reset__'); } catch (e) {}
        }
        resetTracker(el);
        if (setter) setter.call(el, ''); else el.value = '';
        el.dispatchEvent(new Event('input', { bubbles: true }));
        resetTracker(el);
        if (setter) setter.call(el, val); else el.value = val;
        try {
          el.dispatchEvent(new InputEvent('beforeinput', { bubbles: true, cancelable: true, composed: true, inputType: 'insertText', data: val }));
          el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, composed: true, inputType: 'insertText', data: val }));
        } catch (e) {
          el.dispatchEvent(new Event('input', { bubbles: true }));
        }
        el.dispatchEvent(new Event('change', { bubbles: true }));
        return JSON.stringify({ ok: true, value: el.value });
      })();
    """.trimIndent()
  }

  fun buildFillOtpScript(code: String): String {
    val quotedCode = JSONObject.quote(code)
    return """
      (function() {
        var otp = $quotedCode;
        function isVisible(node) {
          if (!node) return false;
          var cur = node;
          while (cur && cur.nodeType === 1) {
            var st = window.getComputedStyle(cur);
            if (st.display === 'none' || st.visibility === 'hidden' || st.opacity === '0') return false;
            cur = cur.parentElement;
          }
          var r = node.getBoundingClientRect();
          return r && r.width > 0 && r.height > 0;
        }
        function setVal(el, v) {
          el.focus();
          var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set;
          try { if (el._valueTracker) el._valueTracker.setValue('__reset__'); } catch (e) {}
          if (setter) setter.call(el, v); else el.value = v;
          try {
            el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, composed: true, inputType: 'insertText', data: v }));
          } catch (e) {
            el.dispatchEvent(new Event('input', { bubbles: true }));
          }
          el.dispatchEvent(new Event('change', { bubbles: true }));
        }
        var inputs = Array.from(document.querySelectorAll('input:not([type="hidden"]):not([type="password"]):not([type="checkbox"]):not([type="radio"])'))
          .filter(function(n) { return isVisible(n) && !n.disabled && !n.readOnly; });
        var singleChars = inputs.filter(function(n) { return n.maxLength === 1 || n.getAttribute('maxlength') === '1'; });
        if (singleChars.length >= otp.length) {
          for (var i = 0; i < otp.length; i++) setVal(singleChars[i], otp[i]);
          return JSON.stringify({ ok: true, mode: 'multi' });
        }
        if (inputs.length >= otp.length && inputs.length <= 8) {
          for (var j = 0; j < otp.length; j++) setVal(inputs[j], otp[j]);
          return JSON.stringify({ ok: true, mode: 'multi-fallback' });
        }
        if (inputs.length > 0) {
          setVal(inputs[0], otp);
          return JSON.stringify({ ok: true, mode: 'single' });
        }
        return JSON.stringify({ ok: false, error: 'OTP input not found' });
      })();
    """.trimIndent()
  }

  fun buildSelectDobScript(year: Int, month: Int, day: Int): String {
    val monthNames = listOf(
      "January", "February", "March", "April", "May", "June",
      "July", "August", "September", "October", "November", "December",
    )
    val mName = monthNames.getOrElse(month - 1) { "June" }
    return """
      (function() {
        var targetYear = '$year';
        var targetMonth = '$mName';
        var targetMonthNum = '$month';
        var targetDay = '$day';
        var filledAny = false;

        var selects = Array.from(document.querySelectorAll('select'));
        selects.forEach(function(sel) {
          var meta = ((sel.name || '') + ' ' + (sel.id || '') + ' ' + (sel.getAttribute('aria-label') || '')).toLowerCase();
          var opts = Array.from(sel.options || []);
          var setter = Object.getOwnPropertyDescriptor(window.HTMLSelectElement.prototype, 'value')?.set;
          function pick(cands) {
            var m = opts.find(function(o) {
              var v = (o.value || '').trim().toLowerCase();
              var t = (o.textContent || '').trim().toLowerCase();
              return cands.some(function(c) { return v === c.toLowerCase() || t === c.toLowerCase() || t.startsWith(c.toLowerCase()); });
            });
            if (m) {
              if (setter) setter.call(sel, m.value); else sel.value = m.value;
              sel.dispatchEvent(new Event('input', { bubbles: true }));
              sel.dispatchEvent(new Event('change', { bubbles: true }));
              filledAny = true;
            }
          }
          if (meta.includes('year') || opts.some(function(o) { return o.textContent.trim() === targetYear; })) {
            pick([targetYear]);
          } else if (meta.includes('month') || opts.some(function(o) { return o.textContent.toLowerCase().includes('january'); })) {
            pick([targetMonth, targetMonth.slice(0, 3), targetMonthNum]);
          } else if (meta.includes('day') || opts.length >= 28 && opts.length <= 32) {
            pick([targetDay, targetDay.padStart(2, '0')]);
          }
        });

        var inputs = Array.from(document.querySelectorAll('input[aria-label*="Year" i], input[placeholder*="Year" i], input[name*="year" i]'));
        inputs.forEach(function(inp) {
          var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set;
          if (setter) setter.call(inp, targetYear); else inp.value = targetYear;
          inp.dispatchEvent(new Event('input', { bubbles: true }));
          inp.dispatchEvent(new Event('change', { bubbles: true }));
          filledAny = true;
        });

        return JSON.stringify({ ok: filledAny });
      })();
    """.trimIndent()
  }

  fun buildExtract2faSecretScript(): String {
    return """
      (function() {
        var text = (document.body && document.body.innerText) || '';
        var codeNodes = Array.from(document.querySelectorAll('code, pre, span, div, p, strong'));
        for (var i = 0; i < codeNodes.length; i++) {
          var raw = (codeNodes[i].innerText || '').trim();
          var compact = raw.replace(/[\s-]/g, '').toUpperCase();
          if (/^[A-Z2-7]{16,64}$/.test(compact) && !/^(AUTHENTICATION|TWOFACTOR|ACCOUNTSCENTER)/.test(compact)) {
            return compact;
          }
        }
        var m = text.replace(/[\s-]+/g, '').toUpperCase().match(/[A-Z2-7]{16,64}/);
        return m ? m[0] : '';
      })();
    """.trimIndent()
  }

  fun buildDetectScreenSignalsScript(): String {
    return """
      (function() {
        var url = window.location.href || '';
        var text = ((document.body && document.body.innerText) || '').replace(/\s+/g, ' ').trim();
        var lower = text.toLowerCase();

        var accessDenied =
          lower.includes('access denied') ||
          lower.includes('you don\'t have permission') ||
          lower.includes('403 forbidden') ||
          lower.includes('too many requests') ||
          lower.includes('temporarily blocked') ||
          lower.includes('temporarily restricted') ||
          lower.includes('action blocked') ||
          lower.includes('rate limit') ||
          lower.includes('error 429');

        var hasCaptcha =
          !!document.querySelector('iframe[src*="recaptcha" i], iframe[src*="arkose" i], iframe[src*="funcaptcha" i], iframe[src*="hcaptcha" i], iframe[src*="turnstile" i]') ||
          lower.includes('human verification') ||
          lower.includes('confirm you\'re human') ||
          lower.includes('security check') ||
          lower.includes('puzzle');

        var hasPhotoUpload =
          !!document.querySelector('input[type="file"]') ||
          lower.includes('upload photo') ||
          lower.includes('upload a photo') ||
          lower.includes('upload your photo') ||
          lower.includes('upload a selfie') ||
          lower.includes('take a selfie');

        var onWaitlist =
          lower.includes('join waitlist') ||
          lower.includes('join the waitlist') ||
          lower.includes('join the waiting list') ||
          lower.includes('you\'re on the waiting list') ||
          lower.includes('isn\'t available in your country');

        var onOtpScreen =
          lower.includes('enter confirmation code') ||
          lower.includes('enter your code') ||
          lower.includes('enter the 6-digit code') ||
          lower.includes('check your email') ||
          lower.includes('check your messages') ||
          !!document.querySelector('input[autocomplete="one-time-code"]');

        var hasEditNumberOrEmail =
          lower.includes('edit number or email') ||
          lower.includes('edit phone number or email') ||
          lower.includes('change email') ||
          lower.includes('use a different');

        var twoFaSuccess =
          lower.includes('your two-factor authentication has been set up') ||
          lower.includes('two-factor authentication is on');

        var needsRelogin =
          (lower.includes('log in') || lower.includes('enter your password') || lower.includes('re-enter password')) &&
          !!document.querySelector('input[type="password"]');

        return JSON.stringify({
          url: url,
          accessDenied: accessDenied,
          hasCaptcha: hasCaptcha,
          hasPhotoUpload: hasPhotoUpload,
          onWaitlist: onWaitlist,
          onOtpScreen: onOtpScreen,
          hasEditNumberOrEmail: hasEditNumberOrEmail,
          twoFaSuccess: twoFaSuccess,
          needsRelogin: needsRelogin
        });
      })();
    """.trimIndent()
  }
}
