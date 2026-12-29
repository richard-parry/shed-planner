/* Companion renderers for dual-provider AI advisors (Design Audit, Substitutions, Schedule, Explainer). */
(function () {
  'use strict';

  function api() {
    return window.ShedAiAsync;
  }

  function renderDesignAudit(data) {
    var a = api();
    var host = document.getElementById('designAuditResultHost');
    if (!a || !host || !data) {
      return;
    }
    a.clearElement(host);

    var metrics = a.el('div', 'planning-metrics');
    metrics.appendChild(a.buildMetric('Verdict', data.overallVerdict || 'REVIEWED'));
    metrics.appendChild(a.buildMetric('Est. Potential Savings', a.formatGbp(data.estimatedPotentialSavingsGbp)));
    metrics.appendChild(a.buildMetric('Provider & Model', (data.providerName || 'AI') + ' (' + (data.modelName || '') + ')'));
    host.appendChild(metrics);

    if (data.executiveSummary) {
      host.appendChild(a.el('p', 'price-summary-note', data.executiveSummary));
    }

    var findings = Array.isArray(data.findings) ? data.findings : [];
    if (findings.length) {
      var grid = a.el('div', 'advisor-card-grid');
      findings.forEach(function (f) {
        var card = a.el('div', 'advisor-item-card');
        var head = a.el('div', 'advisor-item-head');
        head.appendChild(a.el('strong', '', f.title || 'Recommendation'));
        var badges = a.el('div', 'advisor-badges');
        badges.appendChild(a.el('span', 'advisor-pill advisor-pill-cat', f.category || 'COST'));
        var sev = String(f.severity || 'MEDIUM').toUpperCase();
        var sevClass = sev === 'HIGH' ? 'status-fail' : (sev === 'LOW' ? 'status-pass' : 'status-advisory');
        badges.appendChild(a.el('span', 'status-badge ' + sevClass, sev));
        head.appendChild(badges);
        card.appendChild(head);
        if (f.rationale) {
          card.appendChild(a.el('p', 'advisor-text', f.rationale));
        }
        if (f.suggestedChange) {
          var chg = a.el('p', 'advisor-text');
          chg.appendChild(a.el('strong', '', 'Suggested change: '));
          chg.appendChild(document.createTextNode(f.suggestedChange));
          card.appendChild(chg);
        }
        if (f.expectedImpact) {
          var imp = a.el('p', 'advisor-impact');
          imp.appendChild(a.el('strong', '', 'Expected impact: '));
          imp.appendChild(document.createTextNode(f.expectedImpact));
          card.appendChild(imp);
        }
        grid.appendChild(card);
      });
      host.appendChild(grid);
    }

    var runBtn = document.getElementById('designAuditForm:runDesignAuditBtn');
    if (runBtn) {
      runBtn.value = 'Re-run Design Audit';
    }
    var delBtn = document.getElementById('designAuditForm:deleteDesignAuditBtn');
    if (delBtn) {
      delBtn.style.display = '';
    }
  }

  function renderSubstitutions(data) {
    var a = api();
    var host = document.getElementById('substitutionsResultHost');
    if (!a || !host || !data) {
      return;
    }
    a.clearElement(host);

    var metrics = a.el('div', 'planning-metrics');
    metrics.appendChild(a.buildMetric('Current Est. Total', a.formatGbp(data.currentEstimatedTotalGbp)));
    metrics.appendChild(a.buildMetric('Est. Net Cost Delta', a.formatSignedGbp(data.estimatedNetDeltaGbp), a.diffClass(data.estimatedNetDeltaGbp)));
    metrics.appendChild(a.buildMetric('Goal', data.goal || 'BALANCED'));
    metrics.appendChild(a.buildMetric('Provider & Model', (data.providerName || 'AI') + ' (' + (data.modelName || '') + ')'));
    host.appendChild(metrics);

    if (data.summary) {
      host.appendChild(a.el('p', 'price-summary-note', data.summary));
    }

    var options = Array.isArray(data.options) ? data.options : [];
    if (options.length) {
      var scroll = a.el('div', 'table-scroll');
      var table = a.el('table', 'detail-table');
      var thead = a.el('thead');
      var headRow = a.el('tr');
      ['Current Material', 'Catalog Alternative', 'Focus', 'Est. Delta', 'Pros / Cons & Fit']
        .forEach(function (h) { headRow.appendChild(a.el('th', '', h)); });
      thead.appendChild(headRow);
      table.appendChild(thead);

      var tbody = a.el('tbody');
      options.forEach(function (opt) {
        var tr = a.el('tr');
        var curTd = a.el('td');
        curTd.appendChild(a.el('strong', '', opt.currentMaterial || ''));
        tr.appendChild(curTd);

        var altTd = a.el('td');
        altTd.appendChild(a.el('strong', '', opt.suggestedCatalogMaterial || ''));
        if (opt.suggestedSupplier) {
          altTd.appendChild(a.el('div', 'price-item-note', 'Supplier: ' + opt.suggestedSupplier));
        }
        tr.appendChild(altTd);

        var focusTd = a.el('td');
        focusTd.appendChild(a.el('span', 'advisor-pill advisor-pill-cat', opt.focusTag || 'BALANCED'));
        tr.appendChild(focusTd);

        var deltaTd = a.el('td');
        deltaTd.appendChild(a.el('span', a.diffClass(opt.estimatedCostDeltaGbp), a.formatSignedGbp(opt.estimatedCostDeltaGbp)));
        tr.appendChild(deltaTd);

        var notesTd = a.el('td');
        if (opt.pros) {
          var pDiv = a.el('div', 'price-item-note');
          pDiv.appendChild(a.el('strong', '', 'Pros: '));
          pDiv.appendChild(document.createTextNode(opt.pros));
          notesTd.appendChild(pDiv);
        }
        if (opt.cons) {
          var cDiv = a.el('div', 'price-item-note');
          cDiv.appendChild(a.el('strong', '', 'Cons: '));
          cDiv.appendChild(document.createTextNode(opt.cons));
          notesTd.appendChild(cDiv);
        }
        if (opt.suitabilityNote) {
          notesTd.appendChild(a.el('div', 'price-item-note', opt.suitabilityNote));
        }
        tr.appendChild(notesTd);
        tbody.appendChild(tr);
      });
      table.appendChild(tbody);
      scroll.appendChild(table);
      host.appendChild(scroll);
    }

    var runBtn = document.getElementById('substitutionsForm:runSubstitutionsBtn');
    if (runBtn) {
      runBtn.value = 'Refresh Substitutions';
    }
    var delBtn = document.getElementById('substitutionsForm:deleteSubstitutionsBtn');
    if (delBtn) {
      delBtn.style.display = '';
    }
  }

  function renderSchedule(data) {
    var a = api();
    var host = document.getElementById('scheduleResultHost');
    if (!a || !host || !data) {
      return;
    }
    a.clearElement(host);

    var metrics = a.el('div', 'planning-metrics');
    metrics.appendChild(a.buildMetric('Estimated Weekends', String(data.estimatedWeekends || 0)));
    metrics.appendChild(a.buildMetric('Total Build Hours', (data.totalEstimatedHours || 0) + ' hrs'));
    metrics.appendChild(a.buildMetric('Crew', (data.buildersCount || 1) + ' builder(s) · ' + (data.skillLevel || '')));
    metrics.appendChild(a.buildMetric('Provider & Model', (data.providerName || 'AI') + ' (' + (data.modelName || '') + ')'));
    host.appendChild(metrics);

    if (data.summary) {
      host.appendChild(a.el('p', 'price-summary-note', data.summary));
    }

    var prep = Array.isArray(data.preparationChecklist) ? data.preparationChecklist : [];
    if (prep.length) {
      var prepBox = a.el('div', 'advisor-prep-box');
      prepBox.appendChild(a.el('strong', '', 'Before Weekend 1:'));
      var ul = a.el('ul', 'planning-notes-list');
      prep.forEach(function (item) { ul.appendChild(a.el('li', '', item)); });
      prepBox.appendChild(ul);
      host.appendChild(prepBox);
    }

    var sessions = Array.isArray(data.sessions) ? data.sessions : [];
    if (sessions.length) {
      var timeline = a.el('div', 'advisor-card-grid');
      sessions.forEach(function (s) {
        var card = a.el('div', 'advisor-item-card');
        var head = a.el('div', 'advisor-item-head');
        head.appendChild(a.el('strong', '', (s.dayLabel || 'Weekend ' + s.weekendNumber) + ' — ' + (s.focusTitle || '')));
        var badges = a.el('div', 'advisor-badges');
        badges.appendChild(a.el('span', 'advisor-pill advisor-pill-cat', (s.estimatedHours || 0) + ' hrs'));
        if (s.weatherSensitive) {
          badges.appendChild(a.el('span', 'status-badge status-advisory', 'WEATHER'));
        }
        if (s.twoPersonLiftRequired) {
          badges.appendChild(a.el('span', 'status-badge status-fail', '2-PERSON LIFT'));
        }
        head.appendChild(badges);
        card.appendChild(head);

        var tasks = Array.isArray(s.tasks) ? s.tasks : [];
        if (tasks.length) {
          var tList = a.el('ul', 'planning-notes-list');
          tasks.forEach(function (t) { tList.appendChild(a.el('li', '', t)); });
          card.appendChild(tList);
        }
        if (s.weatherNote) {
          var wn = a.el('p', 'advisor-text');
          wn.appendChild(a.el('strong', '', 'Weather: '));
          wn.appendChild(document.createTextNode(s.weatherNote));
          card.appendChild(wn);
        }
        if (s.safetyAndSkillNote) {
          var sn = a.el('p', 'advisor-text');
          sn.appendChild(a.el('strong', '', 'Tip: '));
          sn.appendChild(document.createTextNode(s.safetyAndSkillNote));
          card.appendChild(sn);
        }
        timeline.appendChild(card);
      });
      host.appendChild(timeline);
    }

    var runBtn = document.getElementById('scheduleForm:runScheduleBtn');
    if (runBtn) {
      runBtn.value = 'Regenerate Schedule';
    }
    var delBtn = document.getElementById('scheduleForm:deleteScheduleBtn');
    if (delBtn) {
      delBtn.style.display = '';
    }
  }

  function renderPlanningExplainer(data) {
    var a = api();
    var host = document.getElementById('planningExplainerResultHost');
    if (!a || !host || !data) {
      return;
    }
    a.clearElement(host);

    var metrics = a.el('div', 'planning-metrics');
    metrics.appendChild(a.buildMetric('Provider & Model', (data.providerName || 'AI') + ' (' + (data.modelName || '') + ')'));
    host.appendChild(metrics);

    var grid = a.el('div', 'advisor-card-grid');
    if (data.planningPlainEnglish) {
      var pCard = a.el('div', 'advisor-item-card');
      pCard.appendChild(a.el('strong', '', 'Planning Permission in Plain English'));
      pCard.appendChild(a.el('p', 'advisor-text', data.planningPlainEnglish));
      grid.appendChild(pCard);
    }
    if (data.structuralPlainEnglish) {
      var sCard = a.el('div', 'advisor-item-card');
      sCard.appendChild(a.el('strong', '', 'Structural Checks in Plain English'));
      sCard.appendChild(a.el('p', 'advisor-text', data.structuralPlainEnglish));
      grid.appendChild(sCard);
    }
    host.appendChild(grid);

    var actions = Array.isArray(data.keyActionPoints) ? data.keyActionPoints : [];
    if (actions.length) {
      var actBox = a.el('div', 'advisor-prep-box');
      actBox.appendChild(a.el('strong', '', 'Key Action Points'));
      var ul = a.el('ul', 'planning-notes-list');
      actions.forEach(function (item) { ul.appendChild(a.el('li', '', item)); });
      actBox.appendChild(ul);
      host.appendChild(actBox);
    }

    if (data.neighbourCourtesyNote) {
      var noteBox = a.el('div', 'neighbour-note-box');
      var nHead = a.el('div', 'advisor-item-head');
      nHead.appendChild(a.el('strong', '', 'Draft Neighbour Courtesy Note'));
      var copyBtn = a.el('button', 'btn btn-secondary no-print', 'Copy Note');
      copyBtn.setAttribute('type', 'button');
      copyBtn.onclick = function () { window.copyNeighbourNote(); };
      nHead.appendChild(copyBtn);
      noteBox.appendChild(nHead);
      var pre = a.el('pre', 'neighbour-note-text', data.neighbourCourtesyNote);
      pre.setAttribute('id', 'neighbourNoteText');
      noteBox.appendChild(pre);
      host.appendChild(noteBox);
    }

    if (data.disclaimer) {
      host.appendChild(a.el('p', 'advisor-disclaimer', data.disclaimer));
    }

    var runBtn = document.getElementById('planningExplainerForm:runPlanningExplainerBtn');
    if (runBtn) {
      runBtn.value = 'Regenerate Explanation';
    }
    var delBtn = document.getElementById('planningExplainerForm:deletePlanningExplainerBtn');
    if (delBtn) {
      delBtn.style.display = '';
    }
  }

  window.copyNeighbourNote = function () {
    var node = document.getElementById('neighbourNoteText');
    if (!node || !navigator.clipboard) {
      return;
    }
    navigator.clipboard.writeText(node.textContent || '').then(function () {
      if (api()) {
        api().showStatus('planningExplainerAsyncStatus', 'success', 'Neighbour note copied to clipboard.');
      }
    });
  };

  function init() {
    var a = api();
    var dash = document.getElementById('planDashboard');
    if (!a || !dash || !dash.getAttribute('data-project-id')) {
      return;
    }

    a.bindConfig({
      jobType: 'design-audit',
      sectionId: 'designAuditSection',
      formId: 'designAuditForm',
      deleteBtnId: 'designAuditForm:deleteDesignAuditBtn',
      statusId: 'designAuditAsyncStatus',
      resultHostId: 'designAuditResultHost',
      runningLabel: 'Auditing design, waste, and costs in the background',
      successLabel: 'Design & cost audit complete.',
      clearLabel: 'Design audit cleared.',
      readPayload: function () {
        return { providerOverride: a.readSelectValue('designAuditForm:designAuditProviderOverride') };
      },
      onComplete: function (data) {
        renderDesignAudit(data);
        a.setSectionPrintable('designAuditSection', true);
      },
      onClear: function () {
        a.setSectionPrintable('designAuditSection', false);
        var btn = document.getElementById('designAuditForm:runDesignAuditBtn');
        if (btn) { btn.value = 'Run Design & Cost Audit'; }
        var del = document.getElementById('designAuditForm:deleteDesignAuditBtn');
        if (del) { del.style.display = 'none'; }
      },
    });

    a.bindConfig({
      jobType: 'substitutions',
      sectionId: 'substitutionsSection',
      formId: 'substitutionsForm',
      deleteBtnId: 'substitutionsForm:deleteSubstitutionsBtn',
      statusId: 'substitutionsAsyncStatus',
      resultHostId: 'substitutionsResultHost',
      runningLabel: 'Reviewing catalog alternatives in the background',
      successLabel: 'Material substitution advice ready.',
      clearLabel: 'Material substitution advice cleared.',
      readPayload: function () {
        var goal = document.getElementById('substitutionsForm:substitutionGoal');
        return {
          goal: goal ? goal.value : 'BALANCED',
          providerOverride: a.readSelectValue('substitutionsForm:substitutionsProviderOverride'),
        };
      },
      onComplete: function (data) {
        renderSubstitutions(data);
        a.setSectionPrintable('substitutionsSection', true);
      },
      onClear: function () {
        a.setSectionPrintable('substitutionsSection', false);
        var btn = document.getElementById('substitutionsForm:runSubstitutionsBtn');
        if (btn) { btn.value = 'Suggest Catalog Substitutions'; }
        var del = document.getElementById('substitutionsForm:deleteSubstitutionsBtn');
        if (del) { del.style.display = 'none'; }
      },
    });

    a.bindConfig({
      jobType: 'schedule',
      sectionId: 'scheduleSection',
      formId: 'scheduleForm',
      deleteBtnId: 'scheduleForm:deleteScheduleBtn',
      statusId: 'scheduleAsyncStatus',
      resultHostId: 'scheduleResultHost',
      runningLabel: 'Building your personalized weekend schedule in the background',
      successLabel: 'Weekend build schedule ready.',
      clearLabel: 'Weekend build schedule cleared.',
      readPayload: function () {
        var skill = document.getElementById('scheduleForm:skillLevel');
        var builders = document.getElementById('scheduleForm:buildersCount');
        var hours = document.getElementById('scheduleForm:hoursPerWeekendDay');
        var tools = document.getElementById('scheduleForm:toolLevel');
        return {
          skillLevel: skill ? skill.value : 'INTERMEDIATE',
          buildersCount: builders ? Number(builders.value) : 1,
          hoursPerWeekendDay: hours ? Number(hours.value) : 6,
          toolLevel: tools ? tools.value : 'STANDARD_DIY_POWER_TOOLS',
          providerOverride: a.readSelectValue('scheduleForm:scheduleProviderOverride'),
        };
      },
      onComplete: function (data) {
        renderSchedule(data);
        a.setSectionPrintable('scheduleSection', true);
      },
      onClear: function () {
        a.setSectionPrintable('scheduleSection', false);
        var btn = document.getElementById('scheduleForm:runScheduleBtn');
        if (btn) { btn.value = 'Generate Weekend Schedule'; }
        var del = document.getElementById('scheduleForm:deleteScheduleBtn');
        if (del) { del.style.display = 'none'; }
      },
    });

    a.bindConfig({
      jobType: 'planning-explainer',
      sectionId: 'planningExplainerSection',
      formId: 'planningExplainerForm',
      deleteBtnId: 'planningExplainerForm:deletePlanningExplainerBtn',
      statusId: 'planningExplainerAsyncStatus',
      resultHostId: 'planningExplainerResultHost',
      runningLabel: 'Translating planning and structural checks in the background',
      successLabel: 'Plain-English explanation ready.',
      clearLabel: 'Planning explainer cleared.',
      readPayload: function () {
        var n = document.getElementById('planningExplainerForm:neighbourName');
        var s = document.getElementById('planningExplainerForm:plannedStartNote');
        return {
          neighbourName: n ? n.value : '',
          plannedStartNote: s ? s.value : '',
          providerOverride: a.readSelectValue('planningExplainerForm:explainerProviderOverride'),
        };
      },
      onComplete: function (data) {
        renderPlanningExplainer(data);
        a.setSectionPrintable('planningExplainerSection', true);
        a.setSectionPrintable('panel-planning', true);
      },
      onClear: function () {
        a.setSectionPrintable('planningExplainerSection', false);
        var planningPanel = document.getElementById('panel-planning');
        if (planningPanel && !planningPanel.querySelector('.card:not(.no-print)')) {
          a.setSectionPrintable('panel-planning', false);
        }
        var btn = document.getElementById('planningExplainerForm:runPlanningExplainerBtn');
        if (btn) { btn.value = 'Explain in Plain English'; }
        var del = document.getElementById('planningExplainerForm:deletePlanningExplainerBtn');
        if (del) { del.style.display = 'none'; }
      },
    });
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
