(() => {
  'use strict';

  const state = {
    token: null, user: null, currentResumeId: null, currentResume: null,
    resumes: [],
    cachedJobs: null,
    cachedNews: null,
    cachedSummary: null,
    questions: [], quizId: null, quizIndex: 0, quizAnswers: new Map(), quizFinished: false,
    jobPollTimer: null,
    newsPollTimer: null
  };
  const $ = (id) => document.getElementById(id);
  let toastTimer;

  document.addEventListener('DOMContentLoaded', init);

  function init() {
    restoreSession();
    bindGlobalUI();
    bindUpload();
    bindAuth();
    bindJobs();
    bindNews();
    bindQuiz();
    bindRevisionGuide();
    bindApplications();
    applyResponsivePolish();
    window.addEventListener('resize', applyResponsivePolish);
    renderGuestMetrics();
    if (state.token) { restoreWorkspace(); loadDashboard(); loadApplications(); }
    else restoreCookieSession();
  }

  function applyResponsivePolish() {
    const compact = window.innerWidth <= 600;
    document.querySelectorAll('.section-heading').forEach(heading => {
      heading.style.flexDirection = compact ? 'column' : '';
      const actions = heading.querySelector('.heading-actions');
      if (actions) {
        actions.style.width = compact ? '100%' : '';
        actions.style.display = compact ? 'grid' : '';
        actions.style.gridTemplateColumns = compact ? 'minmax(0, 1fr) minmax(0, 1fr)' : '';
        actions.style.marginTop = compact ? '12px' : '';
      }
    });
    document.querySelectorAll('.portal-grid').forEach(grid => { grid.style.width = compact ? '100%' : ''; grid.style.gridTemplateColumns = compact ? 'minmax(0, 1fr)' : ''; });
    document.querySelectorAll('.portal-card').forEach(card => { card.style.width = compact ? '100%' : ''; card.style.boxSizing = 'border-box'; });
  }

  function bindGlobalUI() {
    const savedTheme = localStorage.getItem('prepline_theme');
    if (savedTheme === 'light') document.body.classList.add('light-mode');
    $('themeToggle').addEventListener('click', () => {
      document.body.classList.toggle('light-mode');
      localStorage.setItem('prepline_theme', document.body.classList.contains('light-mode') ? 'light' : 'dark');
    });
    $('openSidebar').addEventListener('click', () => $('sidebar').classList.add('open'));
    $('closeSidebar').addEventListener('click', () => $('sidebar').classList.remove('open'));
    document.querySelectorAll('.nav-link').forEach(link => link.addEventListener('click', () => {
      document.querySelectorAll('.nav-link').forEach(item => item.classList.remove('nav-active'));
      link.classList.add('nav-active'); $('sidebar').classList.remove('open');
    }));
    $('heroUploadButton').addEventListener('click', () => {
      if (!ensureSignedIn()) return;
      $('upload').scrollIntoView({ behavior: 'smooth', block: 'start' });
      $('resumeFile').click();
    });
    $('authButton').addEventListener('click', () => state.token ? logout(false) : openModal('authModal'));
    document.querySelectorAll('[data-close-modal]').forEach(button => button.addEventListener('click', () => closeModal(button.dataset.closeModal)));
    document.querySelectorAll('.modal-backdrop').forEach(backdrop => backdrop.addEventListener('click', event => {
      if (event.target === backdrop) closeModal(backdrop.id);
    }));
    $('viewTextButton').addEventListener('click', () => openModal('textModal'));
    $('downloadUpgradeButton').addEventListener('click', downloadUpgradedResume);
    $('resumeSelector').addEventListener('change', event => {
      const id = event.target.value;
      if (id) selectResume(id);
    });
    $('deleteResumeButton').addEventListener('click', deleteCurrentResume);
    $('resumeLibrary').addEventListener('click', event => {
      const card = event.target.closest('[data-resume-id]');
      if (card) selectResume(card.dataset.resumeId);
    });
  }

  function bindUpload() {
    const input = $('resumeFile'); const dropZone = $('uploadDropZone');
    input.addEventListener('change', () => updateFileLabel(input.files[0]));
    ['dragenter', 'dragover'].forEach(type => dropZone.addEventListener(type, event => { event.preventDefault(); dropZone.classList.add('dragging'); }));
    ['dragleave', 'drop'].forEach(type => dropZone.addEventListener(type, event => { event.preventDefault(); dropZone.classList.remove('dragging'); }));
    dropZone.addEventListener('drop', event => {
      const file = event.dataTransfer.files[0];
      if (!file) return;
      const transfer = new DataTransfer(); transfer.items.add(file); input.files = transfer.files; updateFileLabel(file);
    });
    $('uploadForm').addEventListener('submit', uploadResume);
  }

  function bindAuth() {
    document.querySelectorAll('[data-auth-tab]').forEach(tab => tab.addEventListener('click', () => switchAuthTab(tab.dataset.authTab)));
    $('loginForm').addEventListener('submit', async event => {
      event.preventDefault();
      await authenticate('/api/auth/login', { email: $('loginEmail').value, password: $('loginPassword').value });
    });
    $('registerForm').addEventListener('submit', async event => {
      event.preventDefault();
      await authenticate('/api/auth/register', { fullName: $('registerName').value, email: $('registerEmail').value, password: $('registerPassword').value });
    });
  }

  function bindJobs() {
    $('refreshJobsButton').addEventListener('click', refreshJobs);
    $('jobsGrid').addEventListener('click', event => {
      const button = event.target.closest('[data-save-job]');
      if (button) saveApplication(JSON.parse(button.dataset.saveJob));
    });
  }

  function bindNews() { $('generateNewsButton').addEventListener('click', generateTodayNews); }
  function bindQuiz() {
    $('startQuizButton').addEventListener('click', startQuiz);
    $('quizPrevious').addEventListener('click', () => { if (state.quizIndex > 0) { state.quizIndex--; renderQuiz(); } });
    $('quizNext').addEventListener('click', nextQuizStep);
    $('closeQuizButton').addEventListener('click', () => closeModal('quizModal'));
  }
  function bindRevisionGuide() { $('downloadRevisionButton').addEventListener('click', downloadRevisionGuide); }
  function bindApplications() {
    $('applicationsList').addEventListener('click', event => {
      const del = event.target.closest('[data-delete-application]');
      if (del) deleteApplication(del.dataset.deleteApplication);
    });
    $('applicationsList').addEventListener('change', event => {
      const select = event.target.closest('[data-application-status]');
      if (select) updateApplication(select.dataset.applicationStatus, { status: select.value });
    });
  }

  async function authenticate(url, body) {
    const form = url.endsWith('login') ? $('loginForm') : $('registerForm');
    const button = form.querySelector('button[type="submit"]');
    setButtonBusy(button, true, 'Please wait…');
    try {
      const data = await api(url, { method: 'POST', body, anonymous: true });
      state.token = data.token; state.user = { fullName: data.fullName, email: data.email };
      localStorage.setItem('prepline_session', JSON.stringify({ token: state.token, user: state.user }));
      renderUser(); closeModal('authModal'); form.reset(); toast(`Welcome${data.fullName ? `, ${data.fullName.split(' ')[0]}` : ''}. Your workspace is ready.`);
      await loadDashboard(); await loadApplications();
    } catch (error) { toast(error.message, true); } finally { setButtonBusy(button, false, url.endsWith('login') ? 'Enter my workspace →' : 'Create my workspace →'); }
  }

  async function uploadResume(event) {
    event.preventDefault();
    if (!ensureSignedIn()) return;
    const file = $('resumeFile').files[0];
    if (!file) { toast('Select a PDF or DOCX resume first.', true); return; }
    if (!/\.(pdf|docx)$/i.test(file.name)) { toast('Only PDF and DOCX files are supported.', true); return; }
    if (file.size > 10 * 1024 * 1024) { toast('The resume must be 10 MB or smaller.', true); return; }
    const formData = new FormData(); formData.append('resume', file); formData.append('jobLocation', $('uploadJobLocation').value.trim());
    const button = $('uploadSubmit'); const progressWrap = $('uploadProgressWrap'); let progress = 7;
    progressWrap.classList.remove('hidden'); updateProgress(progress, 'Uploading securely…'); setButtonBusy(button, true, 'Analyzing…');
    const interval = window.setInterval(() => { progress = Math.min(progress + Math.max(1, Math.round((92 - progress) / 8)), 92); updateProgress(progress, progress < 45 ? 'Extracting resume text…' : 'Generating ATS insights…'); }, 400);
    try {
      const result = await api('/api/resumes/upload', { method: 'POST', body: formData });
      window.clearInterval(interval); updateProgress(100, 'Analysis complete');
      applyResume(result); $('uploadForm').reset(); $('fileLabel').textContent = 'Drag & drop your resume here';
      toast('Resume analyzed. PrepLine is now finding live LinkedIn, Naukri, Indeed, and company-career matches.');
      await loadDashboard(result.resumeId);
      window.setTimeout(() => progressWrap.classList.add('hidden'), 900);
      $('insights').scrollIntoView({ behavior: 'smooth', block: 'start' });
    } catch (error) {
      window.clearInterval(interval); progressWrap.classList.add('hidden'); toast(error.message, true);
    } finally { setButtonBusy(button, false, 'Run AI analysis →'); }
  }

  async function loadDashboard(preferredResumeId) {
    if (!state.token) return;
    const cachedResume = state.currentResume;
    const cachedResumes = [...state.resumes];
    try {
      const summary = await api('/api/dashboard/summary');
      // Do not erase a visible cached workspace just because the DB response is temporarily empty.
      if (!summary.recentResumes.length && cachedResume) {
        state.resumes = cachedResumes;
        renderResumeOptions(cachedResumes); renderResumeLibrary(cachedResumes);
        toast('Saved workspace is shown while the database history is unavailable. Check your MySQL connection if this persists.', true);
        return;
      }
      renderSummary(summary);
      if (preferredResumeId) await selectResume(preferredResumeId, false);
      else if (state.currentResumeId && summary.recentResumes.some(item => String(item.id) === String(state.currentResumeId))) await selectResume(state.currentResumeId, false);
      else if (summary.recentResumes.length) await selectResume(summary.recentResumes[0].id, false);
      else clearAnalysis();
    } catch (error) {
      if (cachedResume) { renderResumeOptions(cachedResumes); renderResumeLibrary(cachedResumes); toast('Showing saved browser workspace. Database refresh failed: ' + error.message, true); }
      else if (state.token) toast(error.message, true);
    }
  }

  async function selectResume(id, showToast = true) {
    if (!state.token || !id) return;
    try {
      const resume = await api(`/api/resumes/${id}`);
      applyResume(resume);
      $('resumeSelector').value = String(resume.resumeId);
      await loadJobs(resume.resumeId);
      await loadNews(resume.resumeId);
      if (resume.resumeTextArray.length && showToast) toast(`Loaded ${resume.originalFilename}.`);
    } catch (error) { toast(error.message, true); }
  }

  async function deleteCurrentResume() {
    if (!ensureSignedIn() || !state.currentResumeId) { toast('Choose a resume to delete.', true); return; }
    const card = state.resumes.find(item => String(item.id) === String(state.currentResumeId));
    if (!window.confirm(`Delete ${card ? card.originalFilename : 'this resume'} and its related application history? This cannot be undone.`)) return;
    try {
      await api(`/api/resumes/${state.currentResumeId}`, { method: 'DELETE' });
      toast('Resume and related application history were deleted.'); state.currentResumeId = null; state.currentResume = null;
      await loadDashboard();
    } catch (error) { toast(error.message, true); }
  }

  async function refreshJobs() {
    if (!ensureSignedIn() || !state.currentResumeId) { if (state.token) toast('Upload or select a resume before refreshing jobs.', true); return; }
    const button = $('refreshJobsButton'); setButtonBusy(button, true, 'Starting search…');
    try {
      const result = await api(`/api/jobs/resumes/${state.currentResumeId}/refresh`, { method: 'POST', body: { location: $('jobLocationInput').value.trim() } });
      renderJobs(result); scheduleJobPolling(result);
      toast('Live job search started. We will show only source-linked openings.');
    } catch (error) { toast(error.message, true); } finally { setButtonBusy(button, false, 'Refresh live jobs ↻'); }
  }

  async function loadJobs(resumeId) {
    if (!state.token || !resumeId) return;
    window.clearTimeout(state.jobPollTimer);
    try {
      const result = await api(`/api/jobs/resumes/${resumeId}`);
      if (String(state.currentResumeId) !== String(resumeId)) return;
      renderJobs(result); scheduleJobPolling(result);
    } catch (error) {
      if (state.token) { $('jobsStatus').textContent = 'Unavailable'; $('jobsMessage').textContent = error.message; }
    }
  }

  function scheduleJobPolling(result) {
    window.clearTimeout(state.jobPollTimer);
    if (result && result.status === 'PENDING' && String(result.resumeId) === String(state.currentResumeId)) {
      state.jobPollTimer = window.setTimeout(() => loadJobs(result.resumeId), 3000);
    }
  }

  function renderJobs(result) {
    state.cachedJobs = result || null;
    const status = result && result.status ? result.status : 'NOT_STARTED';
    const jobs = result && Array.isArray(result.jobs) ? result.jobs : [];
    const portalSearches = result && Array.isArray(result.portalSearches) ? result.portalSearches : [];
    const label = status === 'PENDING' ? 'Searching live web…' : status === 'COMPLETE' ? (jobs.length ? 'Live roles ready' : 'Portal matches ready') : status === 'FAILED' ? 'Retry available' : 'Awaiting resume';
    $('jobsStatus').textContent = label;
    if (result && result.location) $('jobLocationInput').value = result.location;
    $('jobsMessage').textContent = result && result.message ? result.message : 'Choose a resume and start a live job search.';
    const hasProfile = Boolean(result && result.matchedRole);
    $('jobProfile').classList.toggle('hidden', !hasProfile);
    if (hasProfile) {
      $('jobMatchedRole').textContent = result.matchedRole;
      $('jobIndustry').textContent = result.industry || 'Industry inferred from resume';
      $('jobSkills').innerHTML = (result.analyzedSkills || []).map(skill => `<span class="profile-skill">${escapeHtml(skill)}</span>`).join('');
    }
    const directJobs = jobs.map(job => { const payload = escapeAttribute(JSON.stringify({ title: job.title, company: job.company, location: job.location, sourceUrl: job.sourceUrl })); return `<article class="job-card"><div class="job-card-top"><div><h4>${escapeHtml(job.title)}</h4><p class="job-company">${escapeHtml(job.company)}</p></div><span class="job-score">${Number(job.matchScore) || 0}% fit</span></div><p class="job-meta">${escapeHtml([job.location, job.workMode].filter(Boolean).join(' · ') || 'Location not specified')}</p><p class="job-reason">${escapeHtml(job.matchReason || 'Relevant to the skills shown in your resume.')}</p><a class="job-source" href="${escapeAttribute(job.sourceUrl)}" target="_blank" rel="noopener noreferrer">Open role & apply ↗ <span>· ${escapeHtml(job.sourceName || 'Verified job source')}</span></a><button class="secondary-button save-job-button" type="button" data-save-job="${payload}">Save & track application</button></article>`; }).join('');
    const portalCards = portalSearches.map(portal => `<article class="portal-card"><div class="portal-logo">${escapeHtml(portal.portal.charAt(0))}</div><div class="portal-content"><p class="portal-name">${escapeHtml(portal.portal)}</p><p class="portal-query">${escapeHtml(portal.roleQuery)} · ${escapeHtml(portal.location)}</p></div><a class="portal-apply" href="${escapeAttribute(portal.searchUrl)}" target="_blank" rel="noopener noreferrer">${escapeHtml(portal.actionLabel || 'View jobs & apply')} ↗</a></article>`).join('');
    const pending = status === 'PENDING';
    $('jobsGrid').innerHTML = `${directJobs}${!jobs.length && pending ? '<div class="empty-state compact">Searching current sources for roles that fit this resume…</div>' : ''}${portalCards ? `<div class="portal-search-title"><span>Continue on leading job portals</span><small>Live, pre-filled searches based on this resume — open a portal and apply.</small></div><div class="portal-grid">${portalCards}</div>` : ''}${!jobs.length && !portalCards && !pending ? '<div class="empty-state compact">No verified live roles are available yet. Change the location or refresh the search.</div>' : ''}`;
    applyResponsivePolish();
    persistWorkspace();
  }

  async function startQuiz() {
    if (!ensureSignedIn() || !state.currentResumeId) { if (state.token) toast('Select a resume before starting practice.', true); return; }
    const button = $('startQuizButton'); setButtonBusy(button, true, 'Creating practice…');
    try { const result = await api('/api/quizzes/generate', { method: 'POST', body: { resumeId: Number(state.currentResumeId), questionCount: Number($('questionCount').value) } }); state.questions=result.questions||[]; state.quizId=result.quizId; state.quizIndex=0; state.quizAnswers=new Map(); state.quizFinished=false; if(!state.questions.length)throw new Error('No practice questions could be generated.'); $('quizModalTitle').textContent=result.provider==='COHERE'?'Cohere resume-based practice':'Resume-based practice'; renderQuiz(); openModal('quizModal'); }
    catch(error){toast(error.message,true);} finally{setButtonBusy(button,false,'Start practice →');}
  }
  function renderQuiz() { const q=state.questions[state.quizIndex]; if(!q)return; const selected=state.quizAnswers.get(q.id); const letters=['A','B','C','D']; $('quizStep').textContent=`Question ${state.quizIndex+1} of ${state.questions.length}`; $('quizProgress').firstElementChild.style.width=`${((state.quizIndex+1)/state.questions.length)*100}%`; $('quizContent').innerHTML=`<h4>${escapeHtml(q.question)}</h4><div class="quiz-options">${q.options.map((o,i)=>`<label class="quiz-option ${selected===o?'selected':''}"><input type="radio" name="practice-option" data-option="${escapeAttribute(o)}" ${selected===o?'checked':''}><span class="option-letter">${letters[i]}</span><span>${escapeHtml(o)}</span></label>`).join('')}</div>`; document.querySelectorAll('#quizContent [data-option]').forEach(input=>input.addEventListener('change',()=>{state.quizAnswers.set(q.id,input.dataset.option);renderQuiz();})); $('quizPrevious').style.visibility=state.quizIndex?'visible':'hidden'; $('quizNext').textContent=state.quizIndex===state.questions.length-1?'Submit practice →':'Next →'; }
  async function nextQuizStep() { if(state.quizFinished){closeModal('quizModal');await loadDashboard();return;} const q=state.questions[state.quizIndex]; if(!state.quizAnswers.get(q.id)){toast('Choose an answer first.',true);return;} if(state.quizIndex<state.questions.length-1){state.quizIndex++;renderQuiz();return;} const b=$('quizNext');setButtonBusy(b,true,'Scoring…');try{const answers=state.questions.map(q=>({questionId:q.id,userAnswer:state.quizAnswers.get(q.id)}));const r=await api(`/api/quizzes/${state.quizId}/submit`,{method:'POST',body:{answers}});state.quizFinished=true;$('quizStep').textContent='Complete';$('quizContent').innerHTML=`<div class="text-center py-4"><div class="text-5xl font-extrabold text-violet-300">${r.score}%</div><h4 class="mt-4">${r.correctAnswers} of ${r.totalQuestions} correct</h4><p class="mt-3 text-sm text-slate-400">${escapeHtml(r.feedback)}</p></div>`;$('quizPrevious').style.visibility='hidden';$('quizNext').textContent='Finish';toast(`Practice complete — ${r.score}% score.`);}catch(e){toast(e.message,true);setButtonBusy(b,false,'Submit practice →');}}

  async function downloadUpgradedResume() {
    if (!ensureSignedIn() || !state.currentResumeId) { if (state.token) toast('Upload or select a resume before downloading an upgrade.', true); return; }
    const button = $('downloadUpgradeButton'); setButtonBusy(button, true, 'Preparing PDF…');
    try {
      const response = await fetch(`/api/resumes/${state.currentResumeId}/upgrade/download`, { credentials: 'same-origin', headers: { Authorization: `Bearer ${state.token}` } });
      if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        if (response.status === 401) logout(true);
        throw new Error(problem.message || 'Could not generate the upgraded resume.');
      }
      const blob = await response.blob();
      const disposition = response.headers.get('content-disposition') || '';
      const match = disposition.match(/filename="?([^";]+)"?/i);
      const link = document.createElement('a'); link.href = URL.createObjectURL(blob); link.download = match ? match[1] : 'PrepLine_Optimized_Resume.pdf';
      document.body.appendChild(link); link.click(); link.remove(); window.setTimeout(() => URL.revokeObjectURL(link.href), 1000);
      toast('Your ATS-safe upgraded PDF is downloading. Review every detail before applying.');
    } catch (error) { toast(error.message, true); } finally { setButtonBusy(button, false, 'Download upgraded resume ↓'); }
  }

  async function downloadRevisionGuide() {
    if (!ensureSignedIn() || !state.currentResumeId) { if (state.token) toast('Select a resume before downloading the revision guide.', true); return; }
    const button = $('downloadRevisionButton'); setButtonBusy(button, true, 'Preparing PDF…');
    try {
      const response = await fetch(`/api/resumes/${state.currentResumeId}/interview-revision/download`, {
        credentials: 'same-origin', headers: { Authorization: `Bearer ${state.token}` }
      });
      if (!response.ok) {
        if (response.status === 401) await restoreCookieSession();
        const problem = await response.json().catch(() => ({}));
        throw new Error(problem.message || 'Could not generate the interview revision guide.');
      }
      const blob = await response.blob();
      const disposition = response.headers.get('content-disposition') || '';
      const match = disposition.match(/filename="?([^";]+)"?/i);
      const link = document.createElement('a'); link.href = URL.createObjectURL(blob);
      link.download = match ? match[1] : 'PrepLine_Interview_Revision_Guide.pdf';
      document.body.appendChild(link); link.click(); link.remove();
      window.setTimeout(() => URL.revokeObjectURL(link.href), 1000);
      toast('Your interview revision guide PDF is downloading.');
    } catch (error) { toast(error.message, true); }
    finally { setButtonBusy(button, false, 'Download revision guide PDF ↓'); }
  }

  function applyResume(resume) {
    state.currentResumeId = resume.resumeId; state.currentResume = resume;
    const cohereAnalysis = resume.analysisProvider === 'COHERE';
    $('analysisFilename').textContent = resume.originalFilename || 'Your ATS readiness'; $('analysisState').textContent = cohereAnalysis ? 'Cohere analysis complete' : 'Local ATS audit';
    $('analysisHeadline').textContent = resume.atsScore >= 80 ? 'Strong ATS foundation.' : resume.atsScore >= 60 ? 'A promising base with clear gains.' : 'A focused rewrite can lift your fit.';
    $('analysisDescription').textContent = cohereAnalysis ? 'AI reviewed your resume structure, evidence, and role fit. Use the bullets below as your next actions.' : 'Score reflects structure, evidence, action language, and role fit. Add COHERE_API_KEY for deeper AI analysis.';
    applyScore(resume.atsScore, resume.hiringProbability); renderSuggestions(resume.improvementSuggestions || {});
    $('extractedText').textContent = (resume.resumeTextArray || []).join('\n') || 'No text was extracted.';
    if (resume.jobSearchLocation) $('jobLocationInput').value = resume.jobSearchLocation;
    if (state.resumes.length) renderResumeOptions(state.resumes);
    persistWorkspace();
  }

  function applyScore(ats, probability) {
    const safeAts = Number(ats) || 0; const safeProbability = Number(probability) || 0;
    $('analysisAts').textContent = ats === undefined || ats === null ? '—' : `${safeAts}%`;
    $('analysisProbability').textContent = probability === undefined || probability === null ? '—' : `${safeProbability}%`;
    $('probabilityFill').style.width = `${safeProbability}%`;
    $('analysisAts').closest('.score-ring').style.background = `conic-gradient(var(--violet) ${safeAts * 3.6}deg, rgba(135,146,195,.15) 0deg)`;
  }

  function renderSuggestions(suggestions) {
    const entries = Object.entries(suggestions);
    $('suggestionsGrid').innerHTML = entries.length ? entries.map(([section, text]) => {
      const bullets = String(text || '').split(/(?<=[.!?])\s+/).filter(Boolean);
      return `<article class="suggestion-card analysis-card"><h4><span class="analysis-icon">✦</span>${escapeHtml(section)}</h4><ul class="analysis-bullets">${bullets.map(point => `<li>${escapeHtml(point)}</li>`).join('')}</ul></article>`;
    }).join('') : '<div class="empty-state">No recommendations are available yet.</div>';
  }

  function renderResumeOptions(resumes) {
    const current = String(state.currentResumeId || '');
    $('resumeSelector').innerHTML = `<option value="">Upload or select a resume</option>${resumes.map(item => `<option value="${item.id}">${escapeHtml(item.originalFilename)} · ${item.atsScore}% ATS</option>`).join('')}`;
    if (current && resumes.some(item => String(item.id) === current)) $('resumeSelector').value = current;
  }

  function renderResumeLibrary(resumes) {
    $('resumeLibrary').innerHTML = resumes.length ? resumes.map(item => `<article class="resume-item" tabindex="0" data-resume-id="${item.id}"><div class="resume-file">${escapeHtml(item.originalFilename)}</div><div class="resume-date">Analyzed ${formatDate(item.uploadedAt)}</div><div class="resume-scores"><span>ATS <strong>${item.atsScore}%</strong></span><span>Fit <strong>${item.hiringProbability}%</strong></span></div></article>`).join('') : '<div class="empty-state">Upload a resume to build your analysis library.</div>';
  }

  async function generateTodayNews() {
    if (!ensureSignedIn() || !state.currentResumeId) { if (state.token) toast('Select a resume before generating today\'s news.', true); return; }
    const button = $('generateNewsButton'); setButtonBusy(button, true, 'Generating…');
    try {
      const result = await api(`/api/news/resumes/${state.currentResumeId}/refresh`, { method: 'POST' });
      renderNews(result);
      toast(result.status === 'NO_NEWS' ? 'No role-related news is available today. Try again later.' : 'Today\'s role-relevant news brief is ready.');
    } catch (error) { toast(error.message, true); }
    finally { setButtonBusy(button, false, 'Generate Today\'s News ↻'); }
  }

  async function loadNews(resumeId) {
    if (!state.token || !resumeId) return;
    window.clearTimeout(state.newsPollTimer);
    try { const result = await api(`/api/news/resumes/${resumeId}`); renderNews(result); if (result.status === 'PROFILE_PENDING') state.newsPollTimer = window.setTimeout(() => loadNews(resumeId), 3000); }
    catch (error) { $('newsStatus').textContent = 'Unavailable'; $('newsMessage').textContent = error.message; }
  }
  function renderNews(result) {
    state.cachedNews = result || null;
    $('newsStatus').textContent = result.status === 'READY' ? 'Current briefs ready' : result.status === 'PROFILE_PENDING' ? 'Profile pending' : 'News unavailable';
    $('newsMessage').textContent = result.message || 'Current affairs will appear here.';
    const items = result.news || [];
    $('newsGrid').innerHTML = items.length ? items.map(item => `<article class="news-card"><h4>${escapeHtml(item.headline)}</h4><p class="news-meta">${escapeHtml(item.sourceName)} · ${formatDate(item.publishedAt)}</p><p class="news-summary">${escapeHtml(item.summary)}</p><ul class="news-highlights">${(item.highlights || []).map(highlight => `<li>${escapeHtml(highlight)}</li>`).join('')}</ul></article>`).join('') : `<div class="empty-state">${escapeHtml(result.message || 'No role-related news is available today. Generate today\'s news again later.')}</div>`;
    persistWorkspace();
  }

  function clearAnalysis() {
    clearWorkspace();
    state.cachedJobs = null; state.cachedNews = null; state.cachedSummary = null;
    state.currentResumeId = null; state.currentResume = null; $('analysisFilename').textContent = 'Your ATS readiness'; $('analysisState').textContent = 'Awaiting resume';
    $('analysisHeadline').textContent = 'A focused review starts here.'; $('analysisDescription').textContent = 'Upload a text-based PDF or DOCX and PrepLine will extract its content, check structure, and show practical next moves.';
    applyScore(null, null); renderSuggestions({}); $('extractedText').textContent = 'No resume selected.'; $('resumeSelector').value = '';
    window.clearTimeout(state.newsPollTimer); $('newsStatus').textContent = 'Awaiting profile'; $('newsMessage').textContent = 'Upload a resume to receive highlighted, profile-relevant news summaries.'; $('newsGrid').innerHTML = '<div class="empty-state">Upload a resume to receive highlighted, profile-relevant news summaries.</div>';
    window.clearTimeout(state.jobPollTimer); $('jobsStatus').textContent = 'Awaiting resume'; $('jobsMessage').textContent = 'Upload a resume and PrepLine will use Cohere career analysis plus JSearch live listings. No placeholder jobs are shown.'; $('jobProfile').classList.add('hidden'); $('jobsGrid').innerHTML = '<div class="empty-state">Your live, resume-specific job matches will appear here after analysis.</div>';
  }

  function renderSummary(summary) {
    state.cachedSummary = summary; state.resumes = summary.recentResumes || [];
    $('metricResumes').textContent = summary.totalResumesUploaded || 0;
    $('metricAts').textContent = summary.averageAtsScore ? `${formatNumber(summary.averageAtsScore)}%` : '—';
    $('metricProbability').textContent = summary.averageHiringProbability ? `${formatNumber(summary.averageHiringProbability)}%` : '—';
    $('metricQuiz').textContent = summary.historicalQuizCompletions || 0;
    $('metricResumesNote').textContent = summary.totalResumesUploaded === 1 ? '1 document in your library' : 'Documents in your library';
    $('metricQuizNote').textContent = summary.averageQuizScore ? `Average practice score ${formatNumber(summary.averageQuizScore)}%` : 'Take a resume-based practice set';
    renderResumeOptions(state.resumes); renderResumeLibrary(state.resumes); persistWorkspace();
  }

  function renderGuestMetrics() {
    if (state.token) { renderUser(); return; }
    $('metricResumes').textContent = '—'; $('metricAts').textContent = '—'; $('metricProbability').textContent = '—'; $('metricQuiz').textContent = '—';
    $('metricResumesNote').textContent = 'Sign in to track your history'; $('metricQuizNote').textContent = 'Take a resume-based practice set';
    renderResumeLibrary([]); renderUser();
  }

  function renderUser() {
    if (state.user) {
      const shortName = state.user.fullName || state.user.email; $('userName').textContent = shortName.split(' ')[0]; $('userInitial').textContent = shortName.charAt(0).toUpperCase(); $('authButton').title = 'Sign out';
    } else { $('userName').textContent = 'Sign in'; $('userInitial').textContent = '↗'; $('authButton').title = 'Sign in or create an account'; }
  }

  function workspaceKey() { return state.user && state.user.email ? `prepline_workspace_${state.user.email.toLowerCase()}` : 'prepline_workspace'; }
  function persistWorkspace() {
    if (!state.token || !state.currentResume) return;
    try { localStorage.setItem(workspaceKey(), JSON.stringify({ resume: state.currentResume, resumes: state.resumes, summary: state.cachedSummary, jobs: state.cachedJobs, news: state.cachedNews, savedAt: Date.now() })); } catch (_) { }
  }
  function restoreWorkspace() {
    try {
      const stored = JSON.parse(localStorage.getItem(workspaceKey()));
      if (!stored || !stored.resume) return;
      state.resumes = stored.resumes || [];
      state.cachedSummary = stored.summary || null;
      state.cachedJobs = stored.jobs || null; state.cachedNews = stored.news || null;
      if (state.cachedSummary) renderSummary(stored.summary);
      else { renderResumeOptions(state.resumes); renderResumeLibrary(state.resumes); }
      applyResume(stored.resume);
      if (state.cachedJobs) renderJobs(stored.jobs);
      if (state.cachedNews) renderNews(stored.news);
    } catch (_) { }
  }
  function clearWorkspace() { try { localStorage.removeItem(workspaceKey()); } catch (_) { } }

  function updateFileLabel(file) { $('fileLabel').textContent = file ? file.name : 'Drag & drop your resume here'; }
  function updateProgress(percent, label) { $('uploadProgress').style.width = `${percent}%`; $('progressPercent').textContent = `${percent}%`; $('progressLabel').textContent = label; }
  function switchAuthTab(tab) { document.querySelectorAll('.auth-tab').forEach(item => item.classList.toggle('active', item.dataset.authTab === tab)); $('loginForm').classList.toggle('hidden', tab !== 'login'); $('registerForm').classList.toggle('hidden', tab !== 'register'); $('authModalTitle').textContent = tab === 'login' ? 'Welcome back.' : 'Own your next opportunity.'; }
  function openModal(id) { $(id).classList.remove('hidden'); document.body.style.overflow = 'hidden'; }
  function closeModal(id) { $(id).classList.add('hidden'); if (!document.querySelector('.modal-backdrop:not(.hidden)')) document.body.style.overflow = ''; }
  function ensureSignedIn() { if (state.token) return true; toast('Sign in or create an account to save your work.', true); openModal('authModal'); return false; }
  function restoreSession() { try { const saved = JSON.parse(localStorage.getItem('prepline_session')); if (saved && saved.token && saved.user) { state.token = saved.token; state.user = saved.user; } } catch (_) { localStorage.removeItem('prepline_session'); } }
  async function restoreCookieSession() {
    try {
      const response = await fetch('/api/auth/session', { credentials: 'same-origin' });
      if (!response.ok || response.status === 204) return;
      const data = await response.json();
      state.token = data.token; state.user = { fullName: data.fullName, email: data.email };
      localStorage.setItem('prepline_session', JSON.stringify({ token: state.token, user: state.user }));
      renderUser(); restoreWorkspace(); await loadDashboard(); await loadApplications();
    } catch (_) { /* A first-time visitor has no session cookie. */ }
  }
  function logout(silent) { if (state.token) fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' }).catch(() => {}); clearWorkspace(); localStorage.removeItem('prepline_session'); state.token = null; state.user = null; state.resumes = []; clearAnalysis(); renderGuestMetrics(); if (!silent) toast('You have been signed out.'); }
  function setButtonBusy(button, busy, text) { button.disabled = busy; button.dataset.defaultText = button.dataset.defaultText || button.textContent; button.textContent = text; if (!busy) button.textContent = text; }
  function toast(message, isError = false) { const element = $('toast'); element.textContent = message || 'Something went wrong.'; element.classList.toggle('error', isError); element.classList.add('visible'); clearTimeout(toastTimer); toastTimer = setTimeout(() => element.classList.remove('visible'), 4200); }
  function formatNumber(value) { return Number(value).toFixed(Number(value) % 1 ? 1 : 0); }
  function formatDate(value) { try { return new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', year: 'numeric' }).format(new Date(value)); } catch (_) { return ''; } }
  function escapeHtml(value) { const div = document.createElement('div'); div.textContent = String(value ?? ''); return div.innerHTML; }
  function escapeAttribute(value) { return String(value ?? '').replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;'); }

  async function api(url, options = {}) {
    const isForm = options.body instanceof FormData;
    const headers = new Headers(options.headers || {});
    if (state.token && !options.anonymous) headers.set('Authorization', `Bearer ${state.token}`);
    if (options.body && !isForm && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
    const response = await fetch(url, { method: options.method || 'GET', credentials: 'same-origin', headers, body: options.body ? (isForm ? options.body : JSON.stringify(options.body)) : undefined });
    if (response.status === 204) return null;
    const contentType = response.headers.get('content-type') || ''; let data = null;
    if (contentType.includes('application/json')) data = await response.json(); else { const text = await response.text(); data = text ? { message: text } : {}; }
    if (!response.ok) {
      if (response.status === 401 && state.token) logout(true);
      throw new Error(data.message || `Request failed (${response.status}).`);
    }
    return data;
  }
})();
