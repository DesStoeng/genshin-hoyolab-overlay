package com.desstoeng.hoyolaboverlay

object OverlayScripts {
    const val HOYOLAB_MAP_URL =
        "https://act.hoyolab.com/ys/app/interactive-map/index.html?lang=en-us#/map/2"

    /**
     * Port of CLEAN_OVERLAY_CSS + SCRIPT_OVERLAY_HELPER from the Windows Electron edition.
     * Removes dark ocean background (#121921) via SVG luma-to-alpha filter and hides cluttered banners.
     */
    val INJECT_JS: String = """
        (function() {
          if (window.__hoyoAndroidOverlayInjected) return;
          window.__hoyoAndroidOverlayInjected = true;

          const css = `
            html, body, #root, .m-layout, .mhy-map-container, .mhy-game-gis, .mhy-map,
            .leaflet-container, .map-container, .leaflet-pane, .leaflet-tile-pane, .leaflet-tile-container {
              background: transparent !important;
              background-color: transparent !important;
            }
            header, .mhy-header, .hoyolab-header, .header-wrap, .header, .top-bar,
            .app-download-bar, .download-btn, .feedback-btn, .share-btn, .cookie-banner,
            .qr-code-wrap, .download-dialog, .user-guide, .mhy-hoyolab-app-header,
            .map-notice-bar, .bbs-qr, [class*="bbs-qr"], .mihoyo-cookie-tips,
            .strong-tip-closable, .guide-mask, .driver-overlay, #gt-driver-overlay-path, .driver-popover {
              display: none !important;
            }
            .leaflet-tile, img.leaflet-tile, .leaflet-tile-loaded {
              filter: url(#remove-dark-bg) !important;
            }
            .leaflet-tile-pane, .leaflet-tile-container, .map-tile, .leaflet-canvas-div-layer {
              opacity: var(--tile-opacity, 1.0) !important;
              transition: opacity 0.2s ease;
            }
            .leaflet-marker-pane, .leaflet-marker-icon, .marker-container, .point-icon, .marker-icon {
              opacity: 1 !important;
              filter: drop-shadow(0 0 3px rgba(0,0,0,0.95)) drop-shadow(0 0 6px rgba(0,0,0,0.75)) !important;
            }
            .map-loading-mask {
              background: transparent !important;
              pointer-events: none !important;
            }
          `;

          const style = document.createElement('style');
          style.id = '__hoyo_overlay_css';
          style.textContent = css;
          (document.head || document.documentElement).appendChild(style);

          function ensureDarkFilter() {
            if (document.getElementById('__hoyo_dark_remover_svg')) return;
            const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            svg.id = '__hoyo_dark_remover_svg';
            svg.setAttribute('style', 'position:absolute;width:0;height:0;pointer-events:none;overflow:hidden;');
            svg.innerHTML = '<defs><filter id="remove-dark-bg" color-interpolation-filters="sRGB">' +
              '<feColorMatrix type="matrix" values="0 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0.2126 0.7152 0.0722 0 0" result="luma"/>' +
              '<feComponentTransfer in="luma" result="alphaMask"><feFuncA type="linear" slope="4.5" intercept="-0.45"/></feComponentTransfer>' +
              '<feComposite in="SourceGraphic" in2="alphaMask" operator="in"/>' +
              '</filter></defs>';
            (document.documentElement || document.body).appendChild(svg);
          }

          function dismissTutorial() {
            try {
              localStorage.setItem('user_guide_finish', 'true');
              localStorage.setItem('has_shown_guide', 'true');
            } catch (e) {}
            document.querySelectorAll('.driver-overlay, #gt-driver-overlay-path, .driver-popover').forEach(el => el.remove());
          }

          ensureDarkFilter();
          dismissTutorial();
          setInterval(() => { ensureDarkFilter(); dismissTutorial(); }, 2500);
        })();
    """.trimIndent()

    fun setTileOpacityJs(opacity: Float): String =
        "document.documentElement.style.setProperty('--tile-opacity', '$opacity');"
}
