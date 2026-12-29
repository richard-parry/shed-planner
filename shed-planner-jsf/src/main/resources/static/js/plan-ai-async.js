/* Progressive enhancement: runs AI visual, price-check, and coach requests asynchronously so the browser never blocks. */
(function () {
  'use strict';

  var ALLOWED_IMAGE_MIMES = {
    'image/png': true,
    'image/jpeg': true,
    'image/webp': true,
  };
  var POLL_INTERVAL_MS = 1500;
  var activeTimers = [];

  function registerTimer(id, isInterval) {
    activeTimers.push({ id: id, isInterval: isInterval });
    return id;
  }

  function clearAllTimers() {
    for (var i = 0; i < activeTimers.length; i++) {
      if (activeTimers[i].isInterval) {
        clearInterval(activeTimers[i].id);
      } else {
        clearTimeout(activeTimers[i].id);
      }
    }
    activeTimers = [];
  }

  window.addEventListener('beforeunload', clearAllTimers);

  function getProjectId() {
    var dash = document.getElementById('planDashboard');
    return dash ? (dash.getAttribute('data-project-id') || '').trim() : '';
  }

  function getContextPath() {
    var dash = document.getElementById('planDashboard');
    var explicit = dash ? dash.getAttribute('data-context-path') : '';
    return explicit || '';
  }

  function safeHttpUrl(url) {
    if (!url || typeof url !== 'string') {
      return '';
    }
    var trimmed = url.trim();
    var lower = trimmed.toLowerCase();
    if (lower.indexOf('https://') === 0 || lower.indexOf('http://') === 0) {
      return trimmed;
    }
    return '';
  }

  function safeImageDataUri(mime, b64) {
    var safeMime = mime && ALLOWED_IMAGE_MIMES[mime.toLowerCase()] ? mime.toLowerCase() : '';
    if (!safeMime || !b64 || typeof b64 !== 'string') {
      return '';
    }
    return 'data:' + safeMime + ';base64,' + b64.trim();
  }

  function clearElement(el) {
    while (el && el.firstChild) {
      el.removeChild(el.firstChild);
    }
  }

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) {
      node.className = className;
    }
    if (text !== undefined && text !== null) {
      node.textContent = String(text);
    }
    return node;
  }

  function showStatus(statusId, mode, message) {
    var host = document.getElementById(statusId);
    if (!host) {
      return;
    }
    clearElement(host);
    host.hidden = false;
    host.className = 'ai-async-status ai-async-status-' + mode;
    if (mode === 'running') {
      host.appendChild(el('span', 'ai-spinner', ''));
    }
    host.appendChild(el('span', 'ai-async-status-text', message));
  }

  function hideStatus(statusId) {
    var host = document.getElementById(statusId);
    if (!host) {
      return;
    }
    host.hidden = true;
    clearElement(host);
  }

  function setFormBusy(form, busy) {
    if (!form) {
      return;
    }
    var buttons = form.querySelectorAll('input[type="submit"], button[type="submit"]');
    for (var i = 0; i < buttons.length; i++) {
      buttons[i].disabled = busy;
    }
  }

  function formatGbp(val) {
    var num = Number(val);
    return isFinite(num) ? '\u00A3' + num.toFixed(2) : '\u00A30.00';
  }

  function formatSignedGbp(val) {
    var num = Number(val);
    if (!isFinite(num) || num === 0) {
      return '\u00A30.00';
    }
    return (num > 0 ? '+\u00A3' : '-\u00A3') + Math.abs(num).toFixed(2);
  }

  function diffClass(val) {
    var num = Number(val);
    if (!isFinite(num) || num === 0) {
      return 'price-diff-even';
    }
    return num > 0 ? 'price-diff-up' : 'price-diff-down';
  }

  function renderVisualResult(data) {
    var host = document.getElementById('visualResultHost');
    if (!host || !data) {
      return;
    }
    clearElement(host);
    var frame = el('div', 'concept-visual-frame');
    var views = Array.isArray(data.views) ? data.views : [];
    if (views.length > 1) {
      var ext = views.filter(function (v) { return v.category !== 'INTERIOR'; });
      var intl = views.filter(function (v) { return v.category === 'INTERIOR'; });
      if (ext.length) {
        frame.appendChild(el('h4', 'concept-visual-group-title', 'Exterior Angles'));
        var extGrid = el('div', 'concept-visual-gallery');
        ext.forEach(function (v) { extGrid.appendChild(buildVisualCard(v, 'exterior')); });
        frame.appendChild(extGrid);
      }
      if (intl.length) {
        frame.appendChild(el('h4', 'concept-visual-group-title', 'Interior Views'));
        var intGrid = el('div', 'concept-visual-gallery');
        intl.forEach(function (v) { intGrid.appendChild(buildVisualCard(v, 'interior')); });
        frame.appendChild(intGrid);
      }
    } else {
      var singleUri = views.length === 1
        ? safeImageDataUri(views[0].mimeType, views[0].imageBase64)
        : safeImageDataUri(data.mimeType, data.imageBase64);
      if (singleUri) {
        var img = el('img', 'concept-visual-img');
        img.setAttribute('src', singleUri);
        img.setAttribute('alt', 'Shed concept visualization');
        frame.appendChild(img);
      }
    }
    var meta = el('div', 'concept-visual-meta');
    meta.appendChild(el('span', '', 'Model: ' + (data.modelName || 'AI visualizer')));
    meta.appendChild(el('span', '', 'Aspect Ratio: ' + (data.aspectRatio || '16:9')));
    if (views.length > 1) {
      meta.appendChild(el('span', '', 'Views: ' + views.length));
    }
    if (data.settingNote) {
      meta.appendChild(el('span', '', 'Setting: ' + data.settingNote));
    }
    frame.appendChild(meta);
    host.appendChild(frame);

    var genBtn = document.getElementById('visualForm:generateVisualBtn');
    if (genBtn) {
      genBtn.value = 'Regenerate Visual';
    }
    var delBtn = document.getElementById('visualForm:deleteVisualBtn');
    if (delBtn) {
      delBtn.style.display = '';
    }
  }

  function buildVisualCard(v, badgeKind) {
    var fig = el('figure', 'concept-visual-card');
    var uri = safeImageDataUri(v.mimeType, v.imageBase64);
    if (uri) {
      var img = el('img', 'concept-visual-img');
      img.setAttribute('src', uri);
      img.setAttribute('alt', v.label || 'Shed view');
      fig.appendChild(img);
    }
    var cap = el('figcaption', 'concept-visual-caption');
    cap.appendChild(el('span', '', v.label || ''));
    cap.appendChild(el('span', 'visual-badge visual-badge-' + badgeKind, v.category || badgeKind.toUpperCase()));
    fig.appendChild(cap);
    return fig;
  }

  function renderPriceCheckResult(data) {
    var host = document.getElementById('priceCheckResultHost');
    if (!host || !data) {
      return;
    }
    clearElement(host);
    var metrics = el('div', 'planning-metrics');
    metrics.appendChild(buildMetric('Plan Estimate', formatGbp(data.staticTotalGbp)));
    metrics.appendChild(buildMetric('Live UK Estimate', formatGbp(data.liveTotalGbp)));
    var diffMetric = buildMetric('Difference', formatSignedGbp(data.differenceGbp), diffClass(data.differenceGbp));
    metrics.appendChild(diffMetric);
    metrics.appendChild(buildMetric('Model & Region', (data.modelName || 'Gemini') + ' (' + (data.region || 'UK') + ')'));
    host.appendChild(metrics);
    if (data.summary) {
      host.appendChild(el('p', 'price-summary-note', data.summary));
    }

    var scroll = el('div', 'table-scroll');
    var table = el('table', 'detail-table');
    var thead = el('thead');
    var headRow = el('tr');
    ['Material', 'Qty', 'Plan Est. (\u00A3)', 'Live Unit (\u00A3)', 'Live Total (\u00A3)', 'Diff', 'Live Supplier & Notes']
      .forEach(function (h) { headRow.appendChild(el('th', '', h)); });
    thead.appendChild(headRow);
    table.appendChild(thead);

    var tbody = el('tbody');
    (Array.isArray(data.items) ? data.items : []).forEach(function (item) {
      var tr = el('tr');
      var nameTd = el('td');
      nameTd.appendChild(el('strong', '', item.materialName || ''));
      tr.appendChild(nameTd);
      tr.appendChild(el('td', '', (item.quantity || '') + ' ' + (item.unit || '')));
      tr.appendChild(el('td', '', formatGbp(item.staticEstimatedCost)));
      tr.appendChild(el('td', '', formatGbp(item.liveUnitPrice)));
      tr.appendChild(el('td', '', formatGbp(item.liveTotalCost)));
      var diffTd = el('td');
      diffTd.appendChild(el('span', diffClass(item.differenceGbp), formatSignedGbp(item.differenceGbp)));
      tr.appendChild(diffTd);
      var supTd = el('td');
      var safeUrl = safeHttpUrl(item.sourceUrl);
      if (safeUrl) {
        var link = el('a', '', item.liveSupplier || safeUrl);
        link.setAttribute('href', safeUrl);
        link.setAttribute('target', '_blank');
        link.setAttribute('rel', 'noopener noreferrer');
        supTd.appendChild(link);
      } else {
        supTd.appendChild(el('span', '', item.liveSupplier || ''));
      }
      if (item.notes) {
        supTd.appendChild(el('div', 'price-item-note', item.notes));
      }
      tr.appendChild(supTd);
      tbody.appendChild(tr);
    });
    table.appendChild(tbody);
    scroll.appendChild(table);
    host.appendChild(scroll);

    var sources = Array.isArray(data.sources) ? data.sources : [];
    var queries = Array.isArray(data.searchQueries) ? data.searchQueries : [];
    if (sources.length || queries.length) {
      var block = el('div', 'price-sources-block no-print');
      var details = el('details', 'price-sources-details');
      var summary = el('summary', 'price-sources-summary');
      summary.appendChild(el('span', '', 'Sources & Citations'));
      if (sources.length) {
        summary.appendChild(el('span', 'price-sources-count', ' (' + sources.length + ')'));
      }
      details.appendChild(summary);
      var body = el('div', 'price-sources-body');
      if (sources.length) {
        var ul = el('ul', 'price-sources-list');
        sources.forEach(function (src) {
          var sUrl = safeHttpUrl(src.url);
          if (sUrl) {
            var li = el('li');
            var a = el('a', '', src.title || sUrl);
            a.setAttribute('href', sUrl);
            a.setAttribute('target', '_blank');
            a.setAttribute('rel', 'noopener noreferrer');
            li.appendChild(a);
            ul.appendChild(li);
          }
        });
        body.appendChild(ul);
      }
      if (queries.length) {
        var qp = el('div', 'price-query-pills');
        qp.appendChild(el('span', 'planning-metric-label', 'Google Searches Executed:'));
        queries.forEach(function (q) { qp.appendChild(el('span', 'price-query-pill', q)); });
        body.appendChild(qp);
      }
      details.appendChild(body);
      block.appendChild(details);
      host.appendChild(block);
    }

    var runBtn = document.getElementById('priceCheckForm:runPriceCheckBtn');
    if (runBtn) {
      runBtn.value = 'Refresh Live Prices';
    }
    var delBtn = document.getElementById('priceCheckForm:deletePriceCheckBtn');
    if (delBtn) {
      delBtn.style.display = '';
    }
  }

  function buildMetric(label, value, valueClass) {
    var box = el('div', 'planning-metric');
    box.appendChild(el('span', 'planning-metric-label', label));
    box.appendChild(el('strong', valueClass || '', value));
    return box;
  }

  function renderCoachResult(data) {
    var host = document.getElementById('coachResultHost');
    if (!host || !data) {
      return;
    }
    clearElement(host);
    var messages = Array.isArray(data.messages) ? data.messages : [];
    if (!messages.length) {
      return;
    }
    var thread = el('div', 'coach-thread');
    var meta = el('div', 'coach-meta');
    meta.appendChild(el('span', '', 'Model: ' + (data.modelName || 'Gemini')));
    meta.appendChild(el('span', '', 'Messages: ' + messages.length));
    thread.appendChild(meta);
    messages.forEach(function (msg) {
      var isUser = msg.role === 'USER';
      var bubble = el('div', 'coach-msg ' + (isUser ? 'coach-msg-user' : 'coach-msg-assistant'));
      bubble.appendChild(el('span', 'coach-msg-role', isUser ? 'You' : 'Build Coach'));
      bubble.appendChild(el('div', 'coach-msg-content', msg.content || ''));
      thread.appendChild(bubble);
    });
    host.appendChild(thread);

    var questionEl = document.getElementById('coachForm:coachQuestion');
    if (questionEl) {
      questionEl.value = '';
    }
    var clearBtn = document.getElementById('coachForm:clearCoachBtn');
    if (clearBtn) {
      clearBtn.style.display = '';
    }
  }

  function jobStorageKey(projectId, jobType) {
    return 'shed-ai-job:' + projectId + ':' + jobType;
  }

  function saveJobId(projectId, jobType, jobId) {
    try {
      window.sessionStorage.setItem(jobStorageKey(projectId, jobType), jobId);
    } catch (e) { /* ignore storage errors */ }
  }

  function clearJobId(projectId, jobType) {
    try {
      window.sessionStorage.removeItem(jobStorageKey(projectId, jobType));
    } catch (e) { /* ignore storage errors */ }
  }

  function readJobId(projectId, jobType) {
    try {
      return window.sessionStorage.getItem(jobStorageKey(projectId, jobType)) || '';
    } catch (e) {
      return '';
    }
  }

  function startJob(cfg, payload) {
    var projectId = getProjectId();
    if (!projectId) {
      return;
    }
    var form = document.getElementById(cfg.formId);
    setFormBusy(form, true);
    showStatus(cfg.statusId, 'running', cfg.runningLabel + ' (0s) — you can keep browsing tabs…');

    var url = getContextPath() + '/projects/' + encodeURIComponent(projectId) + '/ai/' + cfg.jobType;
    fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify(payload),
    })
      .then(function (resp) {
        return resp.json().then(function (body) {
          return { ok: resp.ok, body: body };
        });
      })
      .then(function (res) {
        if (!res.ok || !res.body || !res.body.jobId) {
          setFormBusy(form, false);
          showStatus(cfg.statusId, 'error', (res.body && res.body.message) || 'Failed to start AI request.');
          return;
        }
        saveJobId(projectId, cfg.jobType, res.body.jobId);
        pollJob(projectId, cfg, res.body.jobId, Date.now());
      })
      .catch(function () {
        setFormBusy(form, false);
        showStatus(cfg.statusId, 'error', 'Network error while contacting server.');
      });
  }

  function pollJob(projectId, cfg, jobId, startedAt) {
    var form = document.getElementById(cfg.formId);
    setFormBusy(form, true);
    var lastRenderedViews = 0;
    var progressSuffix = '';

    var renderRunningStatus = function () {
      var secs = Math.max(0, Math.round((Date.now() - startedAt) / 1000));
      var detail = progressSuffix ? progressSuffix + ', ' + secs + 's' : secs + 's';
      showStatus(cfg.statusId, 'running', cfg.runningLabel + ' (' + detail + ') — you can keep browsing tabs…');
    };

    var elapsedId = registerTimer(
      setInterval(renderRunningStatus, 1000),
      true
    );

    var check = function () {
      var url =
        getContextPath() +
        '/projects/' +
        encodeURIComponent(projectId) +
        '/ai/jobs/' +
        encodeURIComponent(jobId);
      fetch(url, { headers: { Accept: 'application/json' } })
        .then(function (resp) {
          if (resp.status === 404) {
            clearInterval(elapsedId);
            clearJobId(projectId, cfg.jobType);
            setFormBusy(form, false);
            hideStatus(cfg.statusId);
            return null;
          }
          return resp.json();
        })
        .then(function (job) {
          if (!job) {
            return;
          }
          if (job.status === 'RUNNING') {
            if (job.result && cfg.onProgress) {
              var note = cfg.onProgress(job.result, lastRenderedViews);
              if (note) {
                lastRenderedViews = note.renderedCount;
                progressSuffix = note.label || '';
                renderRunningStatus();
              }
            }
            registerTimer(setTimeout(check, POLL_INTERVAL_MS), false);
            return;
          }
          clearInterval(elapsedId);
          clearJobId(projectId, cfg.jobType);
          setFormBusy(form, false);
          if (job.status === 'COMPLETED') {
            cfg.onComplete(job.result);
            showStatus(cfg.statusId, 'success', cfg.successLabel);
          } else {
            showStatus(cfg.statusId, 'error', job.errorMessage || 'AI request failed.');
          }
        })
        .catch(function () {
          clearInterval(elapsedId);
          setFormBusy(form, false);
          showStatus(cfg.statusId, 'error', 'Lost connection while checking AI job status.');
        });
    };

    registerTimer(setTimeout(check, POLL_INTERVAL_MS), false);
  }

  function runDelete(cfg) {
    var projectId = getProjectId();
    if (!projectId) {
      return;
    }
    var form = document.getElementById(cfg.formId);
    setFormBusy(form, true);
    var url = getContextPath() + '/projects/' + encodeURIComponent(projectId) + '/ai/' + cfg.jobType;
    fetch(url, { method: 'DELETE' })
      .then(function (resp) {
        setFormBusy(form, false);
        if (!resp.ok) {
          showStatus(cfg.statusId, 'error', 'Unable to remove saved AI result.');
          return;
        }
        var host = document.getElementById(cfg.resultHostId);
        clearElement(host);
        if (cfg.onClear) {
          cfg.onClear();
        }
        showStatus(cfg.statusId, 'success', cfg.clearLabel);
      })
      .catch(function () {
        setFormBusy(form, false);
        showStatus(cfg.statusId, 'error', 'Network error while removing AI result.');
      });
  }

  function setSectionPrintable(sectionId, printable) {
    if (!sectionId) {
      return;
    }
    var section = document.getElementById(sectionId);
    if (section) {
      section.classList.toggle('no-print', !printable);
    }
  }

  function readSelectValue(id) {
    var node = document.getElementById(id);
    return node && node.value ? node.value : '';
  }

  function bindConfig(cfg) {
    var form = document.getElementById(cfg.formId);
    if (!form) {
      return;
    }
    form.addEventListener('submit', function (event) {
      var submitter = event.submitter;
      var submitId = submitter ? (submitter.id || '') : '';
      if (!window.fetch) {
        return;
      }
      event.preventDefault();
      if (submitId === cfg.deleteBtnId) {
        runDelete(cfg);
        return;
      }
      var payload = cfg.readPayload();
      if (cfg.validate && !cfg.validate(payload)) {
        return;
      }
      startJob(cfg, payload);
    });

    var projectId = getProjectId();
    var saved = projectId ? readJobId(projectId, cfg.jobType) : '';
    if (saved) {
      pollJob(projectId, cfg, saved, Date.now());
    }
  }

  function init() {
    if (!getProjectId()) {
      return;
    }
    bindConfig({
      jobType: 'visual',
      sectionId: 'visualSection',
      formId: 'visualForm',
      deleteBtnId: 'visualForm:deleteVisualBtn',
      statusId: 'visualAsyncStatus',
      resultHostId: 'visualResultHost',
      runningLabel: 'Generating concept visuals in the background',
      successLabel: 'Concept visual generated.',
      clearLabel: 'Concept visual removed.',
      readPayload: function () {
        var note = document.getElementById('visualForm:settingNote');
        var ratio = document.getElementById('visualForm:aspectRatio');
        return {
          settingNote: note ? note.value : '',
          aspectRatio: ratio ? ratio.value : '16:9',
          providerOverride: readSelectValue('visualForm:visualProviderOverride'),
        };
      },
      onProgress: function (data, prevCount) {
        var count = Array.isArray(data.views) ? data.views.length : 0;
        if (count > 0 && count !== prevCount) {
          renderVisualResult(data);
          setSectionPrintable('visualSection', true);
        }
        return {
          renderedCount: count,
          label: count > 0 ? count + '/4 views ready' : '',
        };
      },
      onComplete: function (data) {
        renderVisualResult(data);
        setSectionPrintable('visualSection', true);
      },
      onClear: function () {
        setSectionPrintable('visualSection', false);
        var genBtn = document.getElementById('visualForm:generateVisualBtn');
        if (genBtn) {
          genBtn.value = 'Generate Concept Visual';
        }
        var delBtn = document.getElementById('visualForm:deleteVisualBtn');
        if (delBtn) {
          delBtn.style.display = 'none';
        }
      },
    });

    bindConfig({
      jobType: 'price-check',
      sectionId: 'priceCheckSection',
      formId: 'priceCheckForm',
      deleteBtnId: 'priceCheckForm:deletePriceCheckBtn',
      statusId: 'priceCheckAsyncStatus',
      resultHostId: 'priceCheckResultHost',
      runningLabel: 'Checking live UK supplier prices in the background',
      successLabel: 'Live UK prices updated.',
      clearLabel: 'Live price check cleared.',
      readPayload: function () {
        var region = document.getElementById('priceCheckForm:priceRegion');
        return { region: region ? region.value : 'UK' };
      },
      onComplete: function (data) {
        renderPriceCheckResult(data);
        setSectionPrintable('priceCheckSection', true);
      },
      onClear: function () {
        setSectionPrintable('priceCheckSection', false);
        var runBtn = document.getElementById('priceCheckForm:runPriceCheckBtn');
        if (runBtn) {
          runBtn.value = 'Check Live UK Prices';
        }
        var delBtn = document.getElementById('priceCheckForm:deletePriceCheckBtn');
        if (delBtn) {
          delBtn.style.display = 'none';
        }
      },
    });

    bindConfig({
      jobType: 'coach',
      sectionId: 'coachSection',
      formId: 'coachForm',
      deleteBtnId: 'coachForm:clearCoachBtn',
      statusId: 'coachAsyncStatus',
      resultHostId: 'coachResultHost',
      runningLabel: 'Asking the Build Coach in the background',
      successLabel: 'Build coach replied.',
      clearLabel: 'Build coach conversation cleared.',
      readPayload: function () {
        var q = document.getElementById('coachForm:coachQuestion');
        return {
          question: q ? q.value.trim() : '',
          providerOverride: readSelectValue('coachForm:coachProviderOverride'),
        };
      },
      validate: function (payload) {
        if (!payload.question) {
          showStatus('coachAsyncStatus', 'error', 'Please enter a question for the build coach.');
          return false;
        }
        return true;
      },
      onComplete: function (data) {
        renderCoachResult(data);
        setSectionPrintable('coachSection', true);
      },
      onClear: function () {
        setSectionPrintable('coachSection', false);
        var clearBtn = document.getElementById('coachForm:clearCoachBtn');
        if (clearBtn) {
          clearBtn.style.display = 'none';
        }
      },
    });
  }

  window.ShedAiAsync = {
    bindConfig: bindConfig,
    el: el,
    clearElement: clearElement,
    showStatus: showStatus,
    setSectionPrintable: setSectionPrintable,
    readSelectValue: readSelectValue,
    formatGbp: formatGbp,
    formatSignedGbp: formatSignedGbp,
    diffClass: diffClass,
    buildMetric: buildMetric,
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
