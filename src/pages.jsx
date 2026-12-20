import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowDownToLine, ArrowRight, ArrowUpRight, BadgeCheck, BookOpenCheck, Briefcase,
  Check, ChevronRight, CircleHelp, FileCheck2, FileText, LoaderCircle, MessageSquareText,
  Mic, MicOff, Plus, RefreshCw, RotateCcw, Sparkles, Square, Target, Trash2, Volume2, VolumeX, WandSparkles,
} from 'lucide-react';
import { api, send } from './api.js';
import { useAuth } from './App.jsx';

function PageTitle({ eyebrow, title, description, action }) {
  return <div className="page-title"><div><div className="eyebrow">{eyebrow}</div><h1>{title}</h1><p>{description}</p></div>{action}</div>;
}
function ErrorNote({ children }) { return children ? <div className="alert alert-error">{children}</div> : null; }
function SuccessNote({ children }) { return children ? <div className="alert alert-success">{children}</div> : null; }
function Loading({ label = 'Loading…' }) { return <div className="inline-loading"><LoaderCircle className="spin" size={18} /> {label}</div>; }

export function Dashboard() {
  const { user } = useAuth();
  const [stats, setStats] = useState({ interviews: {}, resumes: [], ats: {} });
  const [error, setError] = useState('');
  useEffect(() => {
    Promise.all([api('/interviews/stats'), api('/resumes'), api('/ats/stats')])
      .then(([interviews, resumes, ats]) => setStats({ interviews, resumes, ats }))
      .catch((e) => setError(e.message));
  }, []);
  const cards = [
    { label: 'Interviews completed', value: stats.interviews.completed ?? '—', foot: 'Your practice adds up', icon: MessageSquareText, tint: 'violet-tint' },
    { label: 'Latest interview score', value: stats.interviews.latestScore == null ? '—' : `${stats.interviews.latestScore}%`, foot: 'A snapshot of your progress', icon: Target, tint: 'blue-tint' },
    { label: 'Resumes created', value: stats.resumes.length, foot: 'Made for your next move', icon: FileText, tint: 'green-tint' },
    { label: 'Latest ATS estimate', value: stats.ats.latestScore == null ? '—' : `${stats.ats.latestScore}%`, foot: 'Role-fit estimate, not a company ATS', icon: FileCheck2, tint: 'amber-tint' },
  ];
  return <div className="page-stack">
    <div className="welcome-banner"><div className="welcome-copy"><div className="eyebrow eyebrow-light"><Sparkles size={14} /> YOUR CAREER, IN MOTION</div><h1>Good things start with<br /><em>showing up prepared.</em></h1><p>Hey {user?.name?.split(' ')[0] || 'there'} — what would you like to work on today?</p><Link className="button button-white" to="/app/interview">Start a mock interview <ArrowRight size={17} /></Link></div><div className="welcome-orbit"><div className="orbit-ring orbit-ring-one" /><div className="orbit-ring orbit-ring-two" /><div className="orbit-center"><Sparkles size={32} /></div><div className="orbit-chip chip-one"><MessageSquareText size={17} /></div><div className="orbit-chip chip-two"><FileCheck2 size={17} /></div><div className="orbit-chip chip-three"><FileText size={17} /></div></div></div>
    <ErrorNote>{error}</ErrorNote>
    <div className="stat-grid">{cards.map(({ label, value, foot, icon: Icon, tint }) => <article className="stat-card" key={label}><div className={`stat-icon ${tint}`}><Icon size={19} /></div><div className="stat-label">{label}</div><div className="stat-value">{value}</div><div className="stat-foot">{foot}</div></article>)}</div>
    <section className="section-block"><div className="section-heading"><div><div className="eyebrow">YOUR NEXT STEP</div><h2>Make a little progress</h2></div><span className="section-meta">Three thoughtful ways to move forward</span></div>
      <div className="feature-grid">
        <Link className="feature-card" to="/app/interview"><div className="feature-card-top"><div className="feature-icon feature-violet"><MessageSquareText size={20} /></div><span className="feature-arrow"><ArrowUpRight size={18} /></span></div><span className="feature-kicker">PRACTICE WITH PURPOSE</span><h3>AI mock interview</h3><p>Find your rhythm with a conversation built around the role you want.</p><span className="feature-link">Set up an interview <ArrowRight size={15} /></span></Link>
        <Link className="feature-card" to="/app/resume"><div className="feature-card-top"><div className="feature-icon feature-blue"><FileText size={20} /></div><span className="feature-arrow"><ArrowUpRight size={18} /></span></div><span className="feature-kicker">TELL YOUR STORY WELL</span><h3>Resume builder</h3><p>Turn your real experience into a clear, confident next-step story.</p><span className="feature-link">Shape your resume <ArrowRight size={15} /></span></Link>
        <Link className="feature-card" to="/app/analyzer"><div className="feature-card-top"><div className="feature-icon feature-green"><FileCheck2 size={20} /></div><span className="feature-arrow"><ArrowUpRight size={18} /></span></div><span className="feature-kicker">GET ROLE-READY</span><h3>ATS resume analyzer</h3><p>See how your resume lines up with a job description, with useful next steps.</p><span className="feature-link">Check your fit <ArrowRight size={15} /></span></Link>
      </div>
    </section>
    <div className="privacy-note"><BadgeCheck size={18} /><span><strong>Your experience stays yours.</strong> AI helps refine what you share—it never makes up qualifications or accomplishments.</span></div>
  </div>;
}

const interviewOptions = {
  role: ['Software Engineer', 'Java Developer', 'Python Developer', 'Frontend Developer', 'Full Stack Developer', 'Product Manager', 'Data Analyst', 'UX Designer', 'Other'],
  level: ['Fresher', 'Intermediate', 'Experienced'],
  category: ['Technical', 'HR', 'Behavioral', 'Mixed'],
  difficulty: ['Easy', 'Medium', 'Hard'],
};

function pickEnglishVoice() {
  if (typeof window === 'undefined' || !window.speechSynthesis) return null;
  const voices = window.speechSynthesis.getVoices();
  if (!voices.length) return null;
  return voices.find((v) => /en[-_]/i.test(v.lang) && /natural|google|aria|guy|jenny|zira|samantha/i.test(v.name))
    || voices.find((v) => /en[-_]US|en[-_]IN|en[-_]GB/i.test(v.lang))
    || voices.find((v) => /^en/i.test(v.lang))
    || voices[0];
}

function stopSpeech() {
  if (typeof window !== 'undefined' && window.speechSynthesis) {
    window.speechSynthesis.cancel();
  }
}

export function Interview() {
  const [config, setConfig] = useState({ role: 'Software Engineer', level: 'Fresher', category: 'Mixed', difficulty: 'Medium' });
  const [session, setSession] = useState(null);
  const [answer, setAnswer] = useState('');
  const [interimText, setInterimText] = useState('');
  const [feedback, setFeedback] = useState(null);
  const [report, setReport] = useState(null);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [voiceEnabled, setVoiceEnabled] = useState(true);
  const [autoListen, setAutoListen] = useState(true);
  const [isSpeaking, setIsSpeaking] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const [voiceNotice, setVoiceNotice] = useState('');
  const recognitionRef = useRef(null);
  const mediaRecorderRef = useRef(null);
  const mediaStreamRef = useRef(null);
  const audioChunksRef = useRef([]);
  const discardRecordingRef = useRef(false);
  const useRecorderModeRef = useRef(false);
  const listeningWantedRef = useRef(false);
  const spokenKeyRef = useRef('');
  const mountedRef = useRef(true);
  const speechSupported = typeof window !== 'undefined' && Boolean(window.SpeechRecognition || window.webkitSpeechRecognition);
  const recorderSupported = typeof window !== 'undefined' && Boolean(navigator.mediaDevices?.getUserMedia && window.MediaRecorder);
  const voiceInputSupported = speechSupported || recorderSupported;
  const ttsSupported = typeof window !== 'undefined' && Boolean(window.speechSynthesis);
  const index = session?.questions?.filter((q) => q.feedback).length || 0;
  const currentQuestion = session?.questions?.[index];
  const allAnswered = Boolean(session?.questions?.length && index >= session.questions.length);

  function releaseMicStream() {
    if (mediaStreamRef.current) {
      mediaStreamRef.current.getTracks().forEach((track) => track.stop());
      mediaStreamRef.current = null;
    }
  }

  function stopListening({ discardRecording = false } = {}) {
    listeningWantedRef.current = false;
    const rec = recognitionRef.current;
    recognitionRef.current = null;
    if (rec) {
      try { rec.stop(); } catch {}
    }
    const recorder = mediaRecorderRef.current;
    if (recorder && recorder.state !== 'inactive') {
      discardRecordingRef.current = discardRecording;
      try { recorder.stop(); } catch {}
      if (discardRecording) {
        mediaRecorderRef.current = null;
        releaseMicStream();
      }
    } else {
      releaseMicStream();
    }
    if (mountedRef.current) {
      setIsListening(false);
      setInterimText('');
    }
  }

  function stopAllAudio() {
    stopSpeech();
    stopListening({ discardRecording: true });
    if (mountedRef.current) setIsSpeaking(false);
  }

  async function startRecording() {
    if (!recorderSupported) {
      setVoiceNotice('Voice recording is not supported in this browser. Please type your answer below.');
      return;
    }
    stopSpeech();
    setIsSpeaking(false);
    stopListening({ discardRecording: true });
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      if (!mountedRef.current) {
        stream.getTracks().forEach((track) => track.stop());
        return;
      }
      mediaStreamRef.current = stream;
      const mimeType = ['audio/webm;codecs=opus', 'audio/webm', 'audio/ogg;codecs=opus', 'audio/mp4']
        .find((type) => MediaRecorder.isTypeSupported?.(type)) || '';
      const recorder = mimeType ? new MediaRecorder(stream, { mimeType }) : new MediaRecorder(stream);
      mediaRecorderRef.current = recorder;
      audioChunksRef.current = [];
      discardRecordingRef.current = false;
      recorder.ondataavailable = (event) => {
        if (event.data && event.data.size > 0) audioChunksRef.current.push(event.data);
      };
      recorder.onstop = async () => {
        const chunks = audioChunksRef.current;
        const type = recorder.mimeType || mimeType || 'audio/webm';
        mediaRecorderRef.current = null;
        audioChunksRef.current = [];
        releaseMicStream();
        if (!mountedRef.current) return;
        setIsListening(false);
        if (discardRecordingRef.current || chunks.length === 0) return;
        const blob = new Blob(chunks, { type });
        if (blob.size < 500) {
          setVoiceNotice('No audio captured. Click Start speaking and speak clearly, or type below.');
          return;
        }
        setBusy('transcribe');
        setVoiceNotice('Transcribing your voice with AI…');
        try {
          const form = new FormData();
          const ext = type.includes('ogg') ? 'ogg' : type.includes('mp4') ? 'mp4' : 'webm';
          form.append('audio', blob, `answer.${ext}`);
          const result = await api('/interviews/transcribe', { method: 'POST', body: form });
          if (!mountedRef.current) return;
          const spoken = (result?.transcript || '').trim();
          if (spoken) {
            setAnswer((prev) => `${prev}${prev && !/\s$/.test(prev) ? ' ' : ''}${spoken}`.slice(0, 6000));
            setVoiceNotice('Voice transcribed! Review below and click Submit answer.');
          } else {
            setVoiceNotice('Could not hear speech clearly. Try speaking closer to the mic or type below.');
          }
        } catch (e) {
          if (mountedRef.current) setVoiceNotice(e.message || 'Could not transcribe audio. You can type your answer below.');
        } finally {
          if (mountedRef.current) setBusy((current) => (current === 'transcribe' ? '' : current));
        }
      };
      recorder.start();
      setIsListening(true);
      setVoiceNotice('Recording your voice… speak your answer, then click Stop listening to transcribe.');
    } catch {
      releaseMicStream();
      setIsListening(false);
      setVoiceNotice('Microphone permission was denied or unavailable. Allow mic access on localhost:5173 or type below.');
    }
  }

  function startListening() {
    if (useRecorderModeRef.current || !speechSupported) {
      startRecording();
      return;
    }
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    stopSpeech();
    setIsSpeaking(false);
    stopListening({ discardRecording: true });
    listeningWantedRef.current = true;
    try {
      const recognition = new SpeechRecognition();
      recognitionRef.current = recognition;
      recognition.lang = 'en-US';
      recognition.continuous = true;
      recognition.interimResults = true;
      recognition.onstart = () => {
        if (!mountedRef.current) return;
        setIsListening(true);
        setVoiceNotice('Listening continuously… speak naturally, then click Stop listening or Submit answer.');
      };
      recognition.onresult = (event) => {
        if (!mountedRef.current) return;
        let finalChunk = '';
        let interimChunk = '';
        for (let i = event.resultIndex; i < event.results.length; i++) {
          const transcript = event.results[i][0]?.transcript || '';
          if (event.results[i].isFinal) {
            finalChunk += `${transcript} `;
          } else {
            interimChunk += transcript;
          }
        }
        if (finalChunk.trim()) {
          const cleaned = finalChunk.trim();
          setAnswer((prev) => `${prev}${prev && !/\s$/.test(prev) ? ' ' : ''}${cleaned}`.slice(0, 6000));
        }
        setInterimText(interimChunk.trim());
      };
      recognition.onerror = (event) => {
        if (!mountedRef.current) return;
        if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
          listeningWantedRef.current = false;
          setVoiceNotice('Microphone permission blocked. Allow mic access in your browser (use http://localhost:5173) or type your answer.');
        } else if (event.error === 'audio-capture') {
          listeningWantedRef.current = false;
          setVoiceNotice('No microphone detected. Check your audio device or type your answer.');
        } else if (event.error === 'network') {
          listeningWantedRef.current = false;
          recognitionRef.current = null;
          useRecorderModeRef.current = true;
          startRecording();
        } else if (event.error === 'no-speech') {
          setVoiceNotice('Still listening — speak whenever you are ready.');
        } else {
          listeningWantedRef.current = false;
          setVoiceNotice('Voice capture stopped. Click Start speaking to try again, or type your answer below.');
        }
      };
      recognition.onend = () => {
        if (!mountedRef.current) return;
        setInterimText('');
        if (listeningWantedRef.current && recognitionRef.current === recognition) {
          try {
            recognition.start();
            return;
          } catch {}
        }
        recognitionRef.current = null;
        setIsListening(false);
        setVoiceNotice((prev) => prev.startsWith('Listening continuously')
          ? 'Microphone stopped. Click Start speaking to continue, or click Submit answer.'
          : prev);
      };
      recognition.start();
    } catch {
      listeningWantedRef.current = false;
      recognitionRef.current = null;
      useRecorderModeRef.current = true;
      startRecording();
    }
  }

  function speakText(text, { thenListen = false } = {}) {
    if (!ttsSupported || !text) {
      if (thenListen && autoListen && voiceInputSupported) startListening();
      return;
    }
    stopListening({ discardRecording: true });
    stopSpeech();
    const utterance = new SpeechSynthesisUtterance(text);
    const voice = pickEnglishVoice();
    if (voice) utterance.voice = voice;
    utterance.lang = voice?.lang || 'en-US';
    utterance.rate = 0.98;
    utterance.onstart = () => {
      if (mountedRef.current) {
        setIsSpeaking(true);
        setVoiceNotice('AI interviewer is speaking…');
      }
    };
    utterance.onend = () => {
      if (!mountedRef.current) return;
      setIsSpeaking(false);
      if (thenListen && autoListen && voiceEnabled && voiceInputSupported) {
        startListening();
      } else {
        setVoiceNotice('Ready — click Start speaking or type your answer.');
      }
    };
    utterance.onerror = () => {
      if (!mountedRef.current) return;
      setIsSpeaking(false);
      setVoiceNotice('Audio playback stopped. Click Repeat to hear the question or Start speaking to answer.');
    };
    window.speechSynthesis.speak(utterance);
  }

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      stopSpeech();
      listeningWantedRef.current = false;
      discardRecordingRef.current = true;
      try { recognitionRef.current?.stop(); } catch {}
      try { mediaRecorderRef.current?.stop(); } catch {}
      releaseMicStream();
    };
  }, []);

  useEffect(() => {
    if (!session || !currentQuestion || feedback || report || !voiceEnabled || !ttsSupported) return;
    const key = `${session._id}-${index}`;
    if (spokenKeyRef.current === key) return;
    spokenKeyRef.current = key;
    const timer = setTimeout(() => {
      speakText(`Question ${index + 1}. ${currentQuestion.question}`, { thenListen: true });
    }, 250);
    return () => clearTimeout(timer);
  }, [session?._id, index, currentQuestion?.question, feedback, report, voiceEnabled]);

  function toggleVoice() {
    if (voiceEnabled) {
      stopAllAudio();
      setVoiceEnabled(false);
      setVoiceNotice('Voice assistant paused. Typing is active.');
    } else {
      setVoiceEnabled(true);
      setVoiceNotice('Voice assistant enabled.');
    }
  }

  function readFeedbackAloud() {
    if (!feedback) return;
    if (isSpeaking) {
      stopSpeech();
      setIsSpeaking(false);
      return;
    }
    const avg = Math.round((feedback.relevance + feedback.technicalAccuracy + feedback.communication) / 3);
    speakText(`Average score ${avg} out of 100. ${feedback.feedback}`);
  }

  async function begin(event) {
    event.preventDefault(); setBusy('generate'); setError(''); setReport(null); spokenKeyRef.current = ''; stopAllAudio();
    try { setSession(await send('/interviews', config)); setFeedback(null); setAnswer(''); setVoiceNotice(''); }
    catch (e) { setError(e.message); } finally { setBusy(''); }
  }
  async function submitAnswer(event) {
    event.preventDefault();
    const finalAnswer = `${answer}${interimText ? `${answer ? ' ' : ''}${interimText}` : ''}`.trim();
    if (!finalAnswer) return;
    stopAllAudio();
    setBusy('evaluate'); setError('');
    try {
      const result = await send(`/interviews/${session._id}/answer`, { answer: finalAnswer });
      setFeedback(result.evaluation);
      setSession((previous) => {
        const questions = previous.questions.map((question, i) => i === result.index ? { ...question, answer: finalAnswer, feedback: result.evaluation } : question);
        return { ...previous, questions };
      });
      setAnswer('');
      setInterimText('');
    } catch (e) { setError(e.message); } finally { setBusy(''); }
  }
  async function finishInterview() {
    stopAllAudio();
    setBusy('report'); setError('');
    try {
      const completed = await send(`/interviews/${session._id}/complete`, {});
      setReport(completed.report);
      setFeedback(null);
    } catch (e) { setError(e.message); } finally { setBusy(''); }
  }
  const startOver = () => {
    stopAllAudio();
    spokenKeyRef.current = '';
    setSession(null); setFeedback(null); setReport(null); setError(''); setBusy(''); setAnswer(''); setInterimText(''); setVoiceNotice('');
  };
  return <div className="page-stack">
    <PageTitle eyebrow="VOICE-LED PRACTICE THAT FEELS REAL" title="Mock interview" description="Your AI interviewer reads questions aloud and listens to your spoken answers — with typing always available." />
    <ErrorNote>{error}</ErrorNote>
    {!session ? <div className="interview-intro-grid">
      <section className="panel interview-setup"><div className="panel-heading"><div><div className="eyebrow">MAKE IT YOURS</div><h2>Set up your practice</h2><p>We’ll shape thoughtful questions around your goals.</p></div><div className="panel-heading-icon"><Mic size={19} /></div></div>
        <form className="form-grid" onSubmit={begin}>
          <label className="field-full">Role<select value={config.role} onChange={(e) => setConfig({ ...config, role: e.target.value })}>{interviewOptions.role.map((item) => <option key={item}>{item}</option>)}</select></label>
          <label>Experience level<select value={config.level} onChange={(e) => setConfig({ ...config, level: e.target.value })}>{interviewOptions.level.map((item) => <option key={item}>{item}</option>)}</select></label>
          <label>Interview type<select value={config.category} onChange={(e) => setConfig({ ...config, category: e.target.value })}>{interviewOptions.category.map((item) => <option key={item}>{item}</option>)}</select></label>
          <label className="field-full">Difficulty<div className="choice-row">{interviewOptions.difficulty.map((item) => <button key={item} type="button" className={`choice-chip ${config.difficulty === item ? 'choice-selected' : ''}`} onClick={() => setConfig({ ...config, difficulty: item })}>{item}</button>)}</div></label>
          <button className="button button-primary field-full" disabled={busy !== ''}>{busy ? <><LoaderCircle size={17} className="spin" /> Creating tailored questions…</> : <><Mic size={17} /> Start voice interview</>}</button>
        </form>
      </section>
      <aside className="interview-side panel"><div className="eyebrow">WHAT TO EXPECT</div><h3>A real voice conversation, on your pace.</h3><p>The AI interviewer asks each question aloud, then listens to your answer continuously and transcribes it live.</p><div className="expect-list"><span><span className="expect-number">01</span> AI reads each question aloud</span><span><span className="expect-number">02</span> Speak naturally with live transcript</span><span><span className="expect-number">03</span> Feedback & personal improvement plan</span></div><div className="gentle-note"><CircleHelp size={17} /><span>Use Chrome, Edge, or Brave on <strong>http://localhost:5173</strong> for microphone access. Typing works anytime as a fallback.</span></div></aside>
    </div> : report ? <section className="panel report-panel"><div className="report-success"><div className="report-check"><Check size={23} /></div><div><div className="eyebrow">SESSION COMPLETE</div><h2>You showed up. That counts.</h2><p>{report.summary}</p></div></div><div className="report-score"><strong>{report.overallScore}</strong><span>out of 100</span></div><div className="report-columns"><div><h3>What went well</h3><ul>{report.strengths.map((item, i) => <li key={`${i}-${item}`}>{item}</li>)}</ul></div><div><h3>Worth working on</h3><ul>{report.weaknesses.map((item, i) => <li key={`${i}-${item}`}>{item}</li>)}</ul></div></div><div className="recommendations"><h3>Your next practice steps</h3>{report.recommendations.map((item, i) => <p key={`${i}-${item}`}><span>{String(i + 1).padStart(2, '0')}</span>{item}</p>)}</div><button className="button button-primary" onClick={startOver}>Practice another interview <ArrowRight size={16} /></button></section>
    : <section className="panel live-interview"><div className="live-top"><div><div className="eyebrow">VOICE PRACTICE SESSION</div><h2>{session.role}</h2><span className="session-tags">{session.level} <i /> {session.category} <i /> {session.difficulty}</span></div><button className="button button-outline" onClick={startOver}>End session</button></div><div className="progress-track"><div style={{ width: `${index / session.questions.length * 100}%` }} /></div><div className="progress-label"><span>QUESTION {Math.min(index + 1, session.questions.length)} OF {session.questions.length}</span><span>{index} answered</span></div>
      <div className={`voice-bar ${isListening ? 'voice-bar-listening' : isSpeaking ? 'voice-bar-speaking' : ''}`}>
        <div className="voice-status">
          <span className={`voice-orb ${isListening ? 'orb-listen' : isSpeaking ? 'orb-speak' : ''}`}>
            {isListening ? <Mic size={15} /> : isSpeaking ? <Volume2 size={15} /> : voiceEnabled ? <Volume2 size={15} /> : <VolumeX size={15} />}
          </span>
          <div>
            <strong>{isListening ? 'Listening to your answer…' : isSpeaking ? 'AI interviewer is speaking…' : voiceEnabled ? 'Voice assistant ready' : 'Voice assistant paused'}</strong>
            <small>{voiceNotice || (autoListen ? 'AI reads the question, then listens automatically.' : 'Click Start speaking when ready.')}</small>
          </div>
        </div>
        <div className="voice-controls">
          {currentQuestion && !feedback && <button type="button" className="button button-soft button-small" onClick={() => speakText(`Question ${index + 1}. ${currentQuestion.question}`, { thenListen: false })} title="Repeat question"><RotateCcw size={14} /> Repeat</button>}
          {(isSpeaking || isListening) && <button type="button" className="button button-outline button-small" onClick={stopAllAudio}><Square size={12} /> Stop</button>}
          <button type="button" className={`button button-small ${voiceEnabled ? 'button-soft' : 'button-outline'}`} onClick={toggleVoice}>{voiceEnabled ? <><Volume2 size={14} /> Voice ON</> : <><VolumeX size={14} /> Voice OFF</>}</button>
          <label className="voice-toggle"><input type="checkbox" checked={autoListen} onChange={(e) => setAutoListen(e.target.checked)} disabled={!voiceEnabled} /><span>Auto-listen</span></label>
        </div>
      </div>
      {currentQuestion && !feedback && <form onSubmit={submitAnswer}><div className="question-card"><div className="question-mark">Q{index + 1}</div><h3>{currentQuestion.question}</h3><p>Answer out loud — your words appear below live. You can edit before submitting.</p></div>
        <div className="voice-answer-panel">
          <div className="voice-action-row">
            <button type="button" className={`mic-hero-button ${isListening ? 'mic-hero-active' : ''}`} disabled={busy === 'transcribe'} onClick={isListening ? () => stopListening() : startListening}>
              {busy === 'transcribe' ? <><LoaderCircle size={18} className="spin" /> Transcribing…</> : isListening ? <><span className="record-dot" /><MicOff size={18} /> Stop listening</> : <><Mic size={18} /> {answer.trim() ? 'Keep speaking' : 'Start speaking'}</>}
            </button>
            <button type="submit" className="button button-primary submit-hero-button" disabled={busy !== '' || !(answer.trim() || interimText.trim())}>
              {busy === 'evaluate' ? <><LoaderCircle size={17} className="spin" /> Reviewing…</> : <>Submit answer <ArrowRight size={16} /></>}
            </button>
          </div>
          <div className="voice-steps">
            <span><b>1.</b> Click Start speaking</span>
            <span><b>2.</b> Speak your answer</span>
            <span><b>3.</b> Click Submit answer</span>
          </div>
          {interimText && <div className="interim-transcript"><span>Hearing:</span> {interimText}</div>}
        </div>
        <label className="answer-label">Transcript / answer <span className="field-hint">Auto-filled as you speak, or edit by typing</span><textarea value={answer} onChange={(e) => setAnswer(e.target.value)} rows="4" maxLength="6000" placeholder="Speak your answer using the microphone above, or type here as a fallback…" required={!interimText.trim()} /></label><div className="answer-bottom"><span>{(answer + interimText).length} / 6000 characters · Use Submit answer above or below</span><button className="button button-outline" disabled={busy !== '' || !(answer.trim() || interimText.trim())}>{busy === 'evaluate' ? <><LoaderCircle size={16} className="spin" /> Reviewing…</> : <>Submit & get feedback <ArrowRight size={15} /></>}</button></div></form>}
      {allAnswered && !feedback && <div className="feedback-card"><div className="feedback-header"><div><div className="eyebrow">ALL QUESTIONS ANSWERED</div><h3>Ready for your final report</h3></div></div><button className="button button-primary" onClick={finishInterview} disabled={busy === 'report'}>{busy === 'report' ? <><LoaderCircle size={17} className="spin" /> Preparing your report…</> : <>Generate final report <ArrowRight size={16} /></>}</button></div>}
      {feedback && !report && <div className="feedback-card"><div className="feedback-header"><div><div className="eyebrow">THOUGHTFUL FEEDBACK</div><h3>Here’s how that answer landed</h3></div><div className="feedback-header-actions"><button type="button" className="button button-soft button-small" onClick={readFeedbackAloud}>{isSpeaking ? <><Square size={12} /> Stop audio</> : <><Volume2 size={14} /> Read aloud</>}</button><div className="score-pill">{Math.round((feedback.relevance + feedback.technicalAccuracy + feedback.communication) / 3)}<small>/100</small></div></div></div><div className="score-bars">{[['Relevance', feedback.relevance], ['Technical accuracy', feedback.technicalAccuracy], ['Communication', feedback.communication]].map(([label, score]) => <div className="score-bar-row" key={label}><span>{label}</span><div className="mini-track"><i style={{ width: `${score}%` }} /></div><b>{score}</b></div>)}</div><div className="feedback-copy"><strong>Feedback</strong><p>{feedback.feedback}</p></div>{feedback.missingConcepts.length > 0 && <div className="missing-box"><strong>Concepts to explore</strong><p>{feedback.missingConcepts.join(' · ')}</p></div>}<div className="improved-answer"><strong>A possible stronger structure</strong><p>{feedback.improvedAnswer}</p></div><button className="button button-primary" disabled={busy === 'report'} onClick={allAnswered ? finishInterview : () => { stopAllAudio(); setFeedback(null); }}>{busy === 'report' ? <><LoaderCircle size={17} className="spin" /> Preparing your report…</> : allAnswered ? <>Finish and view report <ArrowRight size={16} /></> : <>Next question <ArrowRight size={16} /></>}</button></div>}
    </section>}
  </div>;
}

const emptyResume = {
  personal: { name: '', email: '', phone: '', location: '', linkedin: '', website: '', role: '', summary: '' },
  education: [], skills: '', experience: [], projects: [], certifications: '', achievements: '',
};
const emptyExperience = () => ({ company: '', role: '', dates: '', bullets: [''] });
const emptyProject = () => ({ name: '', tech: '', bullets: [''] });
function normalizeResumeContent(raw) {
  const src = raw && typeof raw === 'object' ? raw : {};
  return {
    ...emptyResume,
    ...src,
    personal: { ...emptyResume.personal, ...(src.personal || {}) },
    education: Array.isArray(src.education) ? src.education : [],
    experience: Array.isArray(src.experience)
      ? src.experience.map((item) => ({ ...emptyExperience(), ...item, bullets: Array.isArray(item?.bullets) && item.bullets.length ? item.bullets : [''] }))
      : [],
    projects: Array.isArray(src.projects)
      ? src.projects.map((item) => ({ ...emptyProject(), ...item, bullets: Array.isArray(item?.bullets) && item.bullets.length ? item.bullets : [''] }))
      : [],
  };
}
function TextInput({ label, value, onChange, placeholder = '', type = 'text' }) {
  return <label>{label}<input type={type} value={value || ''} placeholder={placeholder} onChange={(e) => onChange(e.target.value)} /></label>;
}

function ResumePreview({ content, template }) {
  const p = content.personal;
  const sections = (title, items, render) => items?.length > 0 && <section className="preview-section"><h4>{title}</h4>{items.map((item, i) => <div key={i}>{render(item)}</div>)}</section>;
  return <div className={`resume-paper ${template === 'modern' ? 'resume-modern' : ''}`}>
    <header className="resume-preview-header"><h2>{p.name || 'Your Name'}</h2><div className="preview-contact">{[p.email, p.phone, p.location, p.linkedin, p.website].filter(Boolean).join('  ·  ') || 'Email · Phone · Location'}</div><strong>{p.role || 'Professional title'}</strong></header>
    {p.summary && <section className="preview-section"><h4>Professional Summary</h4><p>{p.summary}</p></section>}
    {content.skills && <section className="preview-section"><h4>Skills</h4><p>{content.skills}</p></section>}
    {sections('Experience', content.experience, (item) => <><div className="preview-row"><b>{item.role || 'Role'}</b><span>{item.dates}</span></div><div className="preview-sub">{item.company}</div><ul>{(item.bullets || []).filter(Boolean).map((bullet, i) => <li key={i}>{bullet}</li>)}</ul></>)}
    {sections('Projects', content.projects, (item) => <><div className="preview-row"><b>{item.name || 'Project'}</b><span>{item.tech}</span></div><ul>{(item.bullets || []).filter(Boolean).map((bullet, i) => <li key={i}>{bullet}</li>)}</ul></>)}
    {sections('Education', content.education, (item) => <><div className="preview-row"><b>{item.degree || 'Degree'}</b><span>{item.dates}</span></div><div className="preview-sub">{item.school}</div>{item.details && <p>{item.details}</p>}</>)}
    {content.certifications && <section className="preview-section"><h4>Certifications</h4><p>{content.certifications}</p></section>}
    {content.achievements && <section className="preview-section"><h4>Achievements</h4><p>{content.achievements}</p></section>}
  </div>;
}

export function ResumeBuilder() {
  const [content, setContent] = useState(emptyResume);
  const [resumeId, setResumeId] = useState('');
  const [title, setTitle] = useState('My resume');
  const [template, setTemplate] = useState('classic');
  const [resumes, setResumes] = useState([]);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [targetRole, setTargetRole] = useState('');
  const [aiSuggestions, setAiSuggestions] = useState([]);
  const [exporting, setExporting] = useState('');
  const [sectionOpen, setSectionOpen] = useState({ personal: true });
  useEffect(() => { api('/resumes').then(setResumes).catch((e) => setError(e.message)); }, []);
  const updateContent = (key, value) => setContent((current) => ({ ...current, [key]: value }));
  const updatePersonal = (key, value) => setContent((current) => ({ ...current, personal: { ...current.personal, [key]: value } }));
  function loadResume(resume) {
    setResumeId(resume._id); setTitle(resume.title); setTemplate(resume.template);
    setContent(normalizeResumeContent(resume.content));
    setError(''); setAiSuggestions([]);
    setSuccess(`Editing ${resume.title}`);
  }
  async function saveResume() {
    setBusy('save'); setError(''); setSuccess('');
    try {
      const payload = { title, template, content };
      const saved = await send(resumeId ? `/resumes/${resumeId}` : '/resumes', payload, resumeId ? 'PUT' : 'POST');
      setResumeId(saved._id);
      setResumes((previous) => [saved, ...previous.filter((r) => r._id !== saved._id)]);
      setSuccess('Your resume is saved to your account.');
    } catch (e) { setError(e.message); } finally { setBusy(''); }
  }
  async function downloadResume(format) {
    setExporting(format); setError('');
    try {
      const file = await api(`/resumes/export?format=${format}`, {
        method: 'POST',
        body: JSON.stringify({ title, template, content }),
        responseType: 'blob',
      });
      const url = URL.createObjectURL(file);
      const link = document.createElement('a');
      link.href = url;
      link.download = `${(title || 'hirecraft-resume').replace(/[^a-z0-9._-]/gi, '_')}.${format}`;
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e) { setError(e.message); } finally { setExporting(''); }
  }
  async function generateSummary() {
    const details = [content.skills, ...content.experience.flatMap((e) => [e.role, e.company, ...e.bullets]), ...content.projects.flatMap((p) => [p.name, ...p.bullets])].filter(Boolean).join('\n').trim();
    if (details.length < 20) { setError('Add at least a few real skills, experience, or project details (20+ characters) before drafting a summary with AI.'); return; }
    setBusy('summary'); setError(''); setSuccess('');
    try { const result = await send('/resumes/ai/summary', { role: targetRole || content.personal.role || 'Professional', details }); updatePersonal('summary', result.summary); setSuccess('Summary drafted from your information. Review it before saving.'); }
    catch (e) { setError(e.message); } finally { setBusy(''); }
  }
  async function improveBullets(projectIndex = null) {
    const section = projectIndex === null ? 'experience' : 'projects';
    const item = content[section][projectIndex ?? 0];
    if (!item?.bullets?.some((bullet) => bullet.trim())) { setError('Add at least one real bullet point before asking AI to improve it.'); return; }
    setBusy(`improve-${section}-${projectIndex ?? 0}`); setError(''); setSuccess('');
    try {
      const result = await send('/resumes/ai/improve', { role: targetRole || content.personal.role || 'Professional', bullets: item.bullets.filter((b) => b.trim()) });
      const list = [...content[section]];
      list[projectIndex ?? 0] = { ...item, bullets: result.bullets };
      updateContent(section, list);
      setAiSuggestions(result.suggestions);
      setSuccess('Suggested wording is ready. Check every detail for accuracy.');
    } catch (e) { setError(e.message); } finally { setBusy(''); }
  }
  function updateEntry(section, index, key, value) { updateContent(section, content[section].map((item, i) => i === index ? { ...item, [key]: value } : item)); }
  function updateBullet(section, index, bulletIndex, value) { updateEntry(section, index, 'bullets', content[section][index].bullets.map((bullet, i) => i === bulletIndex ? value : bullet)); }
  function addBullet(section, index) { updateEntry(section, index, 'bullets', [...content[section][index].bullets, '']); }
  function addEntry(section, create) { updateContent(section, [...content[section], create()]); }
  const section = (key, titleText, children, count) => <section className={`editor-section ${sectionOpen[key] ? 'editor-expanded' : ''}`}><button className="editor-section-head" onClick={() => setSectionOpen((old) => ({ ...old, [key]: !old[key] }))}><span><strong>{titleText}</strong>{count != null && <small>{count} {count === 1 ? 'entry' : 'entries'}</small>}</span><ChevronRight size={17} /></button>{sectionOpen[key] && <div className="editor-fields">{children}</div>}</section>;
  return <div className="page-stack">
    <PageTitle eyebrow="YOUR STORY, WELL TOLD" title="Resume builder" description="Build a clean, ATS-friendly resume from your actual experience." action={<div className="resume-download-actions"><button className="button button-outline" onClick={() => downloadResume('pdf')} disabled={Boolean(exporting)}>{exporting === 'pdf' ? <LoaderCircle className="spin" size={15} /> : <ArrowDownToLine size={15} />} PDF</button><button className="button button-outline" onClick={() => downloadResume('docx')} disabled={Boolean(exporting)}>{exporting === 'docx' ? <LoaderCircle className="spin" size={15} /> : <ArrowDownToLine size={15} />} DOCX</button></div>} />
    <ErrorNote>{error}</ErrorNote><SuccessNote>{success}</SuccessNote>
    <div className="resume-toolbar panel"><div className="resume-select-wrap"><label className="compact-label">SAVED RESUMES</label><select value={resumeId} onChange={(e) => { const selected = resumes.find((item) => item._id === e.target.value); if (selected) loadResume(selected); else { setResumeId(''); setTitle('My resume'); setTemplate('classic'); setContent(emptyResume); setAiSuggestions([]); setError(''); setSuccess(''); } }}><option value="">Start a new resume</option>{resumes.map((resume) => <option key={resume._id} value={resume._id}>{resume.title}</option>)}</select></div><div className="resume-toolbar-actions"><label className="resume-title-input"><span className="compact-label">DOCUMENT NAME</span><input value={title} onChange={(e) => setTitle(e.target.value)} /></label><button className="button button-primary" onClick={saveResume} disabled={busy !== ''}>{busy === 'save' ? <LoaderCircle className="spin" size={16} /> : <Check size={16} />} Save resume</button></div></div>
    <div className="builder-grid"><div className="resume-editor panel">
      <div className="builder-intro"><div><div className="eyebrow">EDIT YOUR DETAILS</div><h2>Start with what’s true.</h2></div><span className="builder-step"><span>01</span> PROFILE</span></div>
      {section('personal', 'Personal details', <div className="form-grid compact-grid">
        <TextInput label="Full name" value={content.personal.name} onChange={(v) => updatePersonal('name', v)} placeholder="Your name" />
        <TextInput label="Target role" value={content.personal.role} onChange={(v) => updatePersonal('role', v)} placeholder="e.g. Frontend Developer" />
        <TextInput label="Email" type="email" value={content.personal.email} onChange={(v) => updatePersonal('email', v)} placeholder="you@example.com" />
        <TextInput label="Phone" value={content.personal.phone} onChange={(v) => updatePersonal('phone', v)} placeholder="+1 555 0123" />
        <TextInput label="Location" value={content.personal.location} onChange={(v) => updatePersonal('location', v)} placeholder="City, Country" />
        <TextInput label="LinkedIn" value={content.personal.linkedin} onChange={(v) => updatePersonal('linkedin', v)} placeholder="linkedin.com/in/you" />
        <TextInput label="Portfolio / website" value={content.personal.website} onChange={(v) => updatePersonal('website', v)} placeholder="yourportfolio.com" />
        <label className="field-full">Professional summary<textarea rows="4" value={content.personal.summary} onChange={(e) => updatePersonal('summary', e.target.value)} maxLength="1600" placeholder="A short, specific overview of your experience and direction…" /></label>
        <div className="field-full ai-tool-row"><label>Tailor to a role<input value={targetRole} onChange={(e) => setTargetRole(e.target.value)} placeholder="e.g. Product Designer" /></label><button className="button button-soft" onClick={generateSummary} disabled={busy !== ''}>{busy === 'summary' ? <LoaderCircle className="spin" size={15} /> : <WandSparkles size={15} />} Draft with AI</button></div>
      </div>)}
      {section('skills', 'Skills & strengths', <label>Skills (separate with commas)<textarea rows="3" maxLength="1200" value={content.skills} onChange={(e) => updateContent('skills', e.target.value)} placeholder="JavaScript, React, accessibility, collaboration…" /></label>)}
      {section('experience', 'Experience', <>{content.experience.map((item, i) => <div className="resume-entry" key={i}><div className="entry-top"><strong>Experience {i + 1}</strong><button className="icon-button danger-icon" aria-label="Remove experience" onClick={() => updateContent('experience', content.experience.filter((_, n) => n !== i))}><Trash2 size={15} /></button></div><div className="form-grid compact-grid"><TextInput label="Job title" value={item.role} onChange={(v) => updateEntry('experience', i, 'role', v)} /><TextInput label="Company" value={item.company} onChange={(v) => updateEntry('experience', i, 'company', v)} /><TextInput label="Dates" value={item.dates} onChange={(v) => updateEntry('experience', i, 'dates', v)} placeholder="2023 – Present" /><div className="field-full bullet-list">{item.bullets.map((bullet, bi) => <label key={bi}>Achievement {bi + 1}<textarea rows="2" value={bullet} onChange={(e) => updateBullet('experience', i, bi, e.target.value)} placeholder="What did you do? Keep it factual." /></label>)}<div className="entry-actions"><button className="text-button" onClick={() => addBullet('experience', i)}><Plus size={14} /> Add bullet</button><button className="text-button" onClick={() => improveBullets(i)} disabled={busy !== ''}>{busy === `improve-experience-${i}` ? <LoaderCircle className="spin" size={14} /> : <WandSparkles size={14} />} Improve with AI</button></div></div></div></div>)}<button className="button button-outline button-small" onClick={() => addEntry('experience', emptyExperience)}><Plus size={15} /> Add experience</button></>, content.experience.length)}
      {section('projects', 'Projects', <>{content.projects.map((item, i) => <div className="resume-entry" key={i}><div className="entry-top"><strong>Project {i + 1}</strong><button className="icon-button danger-icon" aria-label="Remove project" onClick={() => updateContent('projects', content.projects.filter((_, n) => n !== i))}><Trash2 size={15} /></button></div><div className="form-grid compact-grid"><TextInput label="Project name" value={item.name} onChange={(v) => updateEntry('projects', i, 'name', v)} /><TextInput label="Tools / technologies" value={item.tech} onChange={(v) => updateEntry('projects', i, 'tech', v)} /><div className="field-full bullet-list">{item.bullets.map((bullet, bi) => <label key={bi}>Description {bi + 1}<textarea rows="2" value={bullet} onChange={(e) => updateBullet('projects', i, bi, e.target.value)} placeholder="What did you build or contribute?" /></label>)}<div className="entry-actions"><button className="text-button" onClick={() => addBullet('projects', i)}><Plus size={14} /> Add bullet</button><button className="text-button" onClick={() => improveBullets(i)} disabled={busy !== ''}>{busy === `improve-projects-${i}` ? <LoaderCircle className="spin" size={14} /> : <WandSparkles size={14} />} Improve with AI</button></div></div></div></div>)}<button className="button button-outline button-small" onClick={() => addEntry('projects', emptyProject)}><Plus size={15} /> Add project</button></>, content.projects.length)}
      {section('education', 'Education', <>{content.education.map((item, i) => <div className="resume-entry" key={i}><div className="entry-top"><strong>Education {i + 1}</strong><button className="icon-button danger-icon" aria-label="Remove education" onClick={() => updateContent('education', content.education.filter((_, n) => n !== i))}><Trash2 size={15} /></button></div><div className="form-grid compact-grid"><TextInput label="School" value={item.school} onChange={(v) => updateEntry('education', i, 'school', v)} /><TextInput label="Degree / program" value={item.degree} onChange={(v) => updateEntry('education', i, 'degree', v)} /><TextInput label="Dates" value={item.dates} onChange={(v) => updateEntry('education', i, 'dates', v)} placeholder="2020 – 2024" /><label className="field-full">Details<input value={item.details} onChange={(e) => updateEntry('education', i, 'details', e.target.value)} placeholder="Relevant coursework, honors…" /></label></div></div>)}<button className="button button-outline button-small" onClick={() => addEntry('education', () => ({ school: '', degree: '', dates: '', details: '' }))}><Plus size={15} /> Add education</button></>, content.education.length)}
      {section('extras', 'Certifications & achievements', <div className="form-grid compact-grid"><label>Certifications<textarea rows="3" value={content.certifications} onChange={(e) => updateContent('certifications', e.target.value)} placeholder="One per line" /></label><label>Achievements<textarea rows="3" value={content.achievements} onChange={(e) => updateContent('achievements', e.target.value)} placeholder="One per line" /></label></div>)}
      {aiSuggestions.length > 0 && <div className="suggestion-box"><strong>Suggestions to consider</strong>{aiSuggestions.map((suggestion, i) => <p key={`${i}-${suggestion}`}>• {suggestion}</p>)}</div>}
      <button className="button button-primary button-wide save-bottom" onClick={saveResume} disabled={busy !== ''}><Check size={16} /> Save resume</button>
    </div><aside className="preview-column"><div className="preview-toolbar"><div><div className="eyebrow">LIVE PREVIEW</div><span>Updates as you edit</span></div><div className="template-picker"><button className={template === 'classic' ? 'template-active' : ''} onClick={() => setTemplate('classic')}>Classic</button><button className={template === 'modern' ? 'template-active' : ''} onClick={() => setTemplate('modern')}>Modern</button></div></div><ResumePreview content={content} template={template} /><div className="preview-tip"><Sparkles size={15} /><span>ATS-friendly templates keep layout simple and readable.</span></div></aside></div>
    <div className="print-only"><ResumePreview content={content} template={template} /></div>
  </div>;
}

function ScoreRing({ value }) {
  return <div className="score-ring" style={{ '--score': `${value * 3.6}deg` }}><div><strong>{value}</strong><span>ESTIMATED FIT</span></div></div>;
}
function downloadText(filename, text) {
  const url = URL.createObjectURL(new Blob([text], { type: 'text/plain;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function ResumeAnalyzer() {
  const [file, setFile] = useState(null);
  const [jobTitle, setJobTitle] = useState('');
  const [description, setDescription] = useState('');
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function analyze(event) {
    event.preventDefault();
    if (!file) { setError('Choose a PDF or DOCX resume first.'); return; }
    setBusy(true); setError(''); setResult(null);
    const form = new FormData();
    form.append('resume', file); form.append('jobTitle', jobTitle || 'Target role'); form.append('jobDescription', description);
    try { setResult(await api('/ats/analyze', { method: 'POST', body: form })); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  const exportResult = () => {
    if (!result) return;
    const body = [
      `HireCraft resume match estimate — ${result.jobTitle}`,
      `Estimated compatibility: ${result.score}/100`,
      "This is an estimate based on transparent criteria, not a score from a company's ATS.",
      '', 'Matched skills', ...result.matchedSkills.map((item) => `- ${item}`),
      '', 'Missing skills', ...result.missingSkills.map((item) => `- ${item}`),
      '', 'Missing keywords', ...result.missingKeywords.map((item) => `- ${item}`),
      '', 'Formatting', ...result.formattingIssues.map((item) => `- ${item}`),
      '', 'Recommendations', ...result.recommendations.map((item) => `- ${item}`),
      '', 'Improved bullets', ...result.improvedBullets.map((item) => `- ${item}`),
    ].join('\n');
    downloadText('hirecraft-resume-analysis.txt', body);
  };
  return <div className="page-stack">
    <PageTitle eyebrow="A CLEARER READ ON ROLE FIT" title="ATS resume analyzer" description="Compare your resume with a role and find practical improvements grounded in your experience." />
    <div className="analyzer-layout"><form className="panel analyzer-form" onSubmit={analyze}><div className="panel-heading"><div><div className="eyebrow">START WITH THE ROLE</div><h2>Make your next application count.</h2><p>We compare your resume content with the job description using AI.</p></div><div className="panel-heading-icon green-tint"><FileCheck2 size={19} /></div></div>
      <div className="field-group"><span>Resume document</span><span className="field-hint">PDF or DOCX · up to 8 MB</span><label className={`upload-zone ${file ? 'upload-has-file' : ''}`}><input type="file" accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document" onChange={(e) => setFile(e.target.files?.[0] || null)} /><span className="upload-icon"><FileText size={21} /></span><strong>{file ? file.name : 'Choose your resume'}</strong><small>{file ? `${(file.size / 1024 / 1024).toFixed(2)} MB · Click to change` : 'or drop a PDF / DOCX here'}</small></label></div>
      <label>Job title <span className="field-hint">Optional</span><input value={jobTitle} onChange={(e) => setJobTitle(e.target.value)} placeholder="e.g. Software Engineer" /></label>
      <label>Job description <span className="field-hint">At least 80 characters</span><textarea rows="9" maxLength="12000" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Paste the role description to see how your experience lines up…" required minLength="80" /></label>
      <ErrorNote>{error}</ErrorNote><button className="button button-primary button-wide" disabled={busy}>{busy ? <><LoaderCircle className="spin" size={17} /> Reading your resume and comparing the role…</> : <><Sparkles size={17} /> Analyze my resume</>}</button><div className="privacy-small"><BadgeCheck size={15} /> Your document is analyzed securely and is not shared with employers.</div>
    </form><div className="analyzer-results">{result ? <>
      <div className="result-header"><div><div className="eyebrow">YOUR ROLE-FIT SNAPSHOT</div><h2>{result.jobTitle}</h2><span className="muted">{result.fileName}</span></div><button className="button button-outline button-small" onClick={exportResult}><ArrowDownToLine size={15} /> Export report</button></div>
      <div className="score-card panel"><ScoreRing value={result.score} /><div className="score-explainer"><div className="eyebrow">ESTIMATED COMPATIBILITY</div><h3>A useful starting point, not a verdict.</h3><p>This estimate reflects skills match, experience relevance, keyword coverage and readability. It is not a score from a company's applicant tracking system.</p></div></div>
      <div className="breakdown-card panel"><h3>How the estimate is built</h3>{[['Skills match', result.scoreBreakdown.skillsMatch], ['Experience relevance', result.scoreBreakdown.experienceRelevance], ['Keyword coverage', result.scoreBreakdown.keywordCoverage], ['Readability', result.scoreBreakdown.readability]].map(([label, score]) => <div className="breakdown-row" key={label}><span>{label}</span><div className="breakdown-track"><i style={{ width: `${score}%` }} /></div><b>{score}</b></div>)}</div>
      <div className="match-grid"><div className="match-card matched"><div className="match-card-heading"><Check size={16} /><h3>Already coming through</h3></div>{result.matchedSkills.length ? <div className="keyword-list">{result.matchedSkills.map((s) => <span key={s}>{s}</span>)}</div> : <p>No clear matches identified yet.</p>}</div><div className="match-card missing"><div className="match-card-heading"><Target size={16} /><h3>Worth making visible</h3></div><div className="missing-subhead">Skills to consider</div>{result.missingSkills.length ? <div className="keyword-list">{result.missingSkills.map((s) => <span key={s}>{s}</span>)}</div> : <p>No obvious skill gaps found.</p>}<div className="missing-subhead">Keywords not found</div>{result.missingKeywords.length ? <div className="keyword-list">{result.missingKeywords.map((s) => <span key={s}>{s}</span>)}</div> : <p>No obvious keyword gaps found.</p>}<small>Only add these if they accurately reflect your experience.</small></div></div>
      <div className="panel result-detail"><div className="eyebrow">EXPERIENCE & READABILITY</div><h3>What the comparison noticed</h3><p>{result.experienceRelevance}</p>{result.formattingIssues.length > 0 && <><h4>Formatting notes</h4><ul>{result.formattingIssues.map((item, i) => <li key={`${i}-${item}`}>{item}</li>)}</ul></>}{result.weakBullets.length > 0 && <><h4>Bullets that could be more specific</h4><ul>{result.weakBullets.map((item, i) => <li key={`${i}-${item}`}>{item}</li>)}</ul></>}</div>
      <div className="panel result-detail"><div className="eyebrow">YOUR NEXT EDITS</div><h3>Practical recommendations</h3><ol className="recommendation-list">{result.recommendations.map((item, i) => <li key={`${i}-${item}`}><span>{i + 1}</span>{item}</li>)}</ol>{result.improvedBullets.length > 0 && <><h4>Grounded bullet suggestions</h4><div className="improved-bullets">{result.improvedBullets.map((item, i) => <p key={`${i}-${item}`}>{item}</p>)}</div><small>These suggestions use your resume content only. Confirm accuracy before using.</small></>}</div>
      </> : <div className="empty-analysis"><div className="empty-illustration"><div><FileCheck2 size={29} /></div><span><Sparkles size={15} /></span></div><div className="eyebrow">A THOUGHTFUL SECOND LOOK</div><h2>See the connection between your experience and the role.</h2><p>Your personalized comparison will appear here, including matched skills, gaps, clarity notes, and practical edits.</p><div className="empty-checks"><span><Check size={15} /> Skills and keyword coverage</span><span><Check size={15} /> Clear, transparent score breakdown</span><span><Check size={15} /> Suggestions grounded in your resume</span></div><div className="estimate-disclaimer"><CircleHelp size={15} /> This tool gives an estimate—not a company's ATS score.</div></div>}</div></div>
  </div>;
}

export function History() {
  const [interviews, setInterviews] = useState([]);
  const [analyses, setAnalyses] = useState([]);
  const [resumes, setResumes] = useState([]);
  const [error, setError] = useState('');
  useEffect(() => { Promise.all([api('/interviews/history'), api('/ats/history'), api('/resumes')]).then(([i, a, r]) => { setInterviews(i); setAnalyses(a); setResumes(r); }).catch((e) => setError(e.message)); }, []);
  const sorted = useMemo(() => [...interviews.map((item) => ({ ...item, type: 'Interview' })), ...analyses.map((item) => ({ ...item, type: 'ATS analysis' })), ...resumes.map((item) => ({ ...item, type: 'Resume', createdAt: item.updatedAt }))].sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt)), [interviews, analyses, resumes]);
  return <div className="page-stack"><PageTitle eyebrow="YOUR WORK, ALL IN ONE PLACE" title="History" description="A personal record of practice sessions, resume drafts, and role-fit comparisons." /><ErrorNote>{error}</ErrorNote><section className="panel history-panel"><div className="history-table-head"><span>ACTIVITY</span><span>TYPE</span><span>RESULT</span><span>DATE</span></div>{sorted.length ? sorted.map((item) => <div className="history-row" key={`${item.type}-${item._id}`}><div className="history-title"><span className={`history-icon history-${item.type === 'Interview' ? 'interview' : item.type === 'Resume' ? 'resume' : 'analysis'}`}>{item.type === 'Interview' ? <MessageSquareText size={16} /> : item.type === 'Resume' ? <FileText size={16} /> : <FileCheck2 size={16} />}</span><span><strong>{item.role || item.jobTitle || item.title || 'Career session'}</strong><small>{item.type === 'Interview' ? `${item.category} · ${item.level}` : item.type === 'Resume' ? 'Personal resume' : item.fileName}</small></span></div><span className="history-type">{item.type}</span><span className="history-score">{item.type === 'Interview' ? (item.report?.overallScore != null ? `${item.report.overallScore}%` : item.status.replace('_', ' ')) : item.type === 'Resume' ? item.template : `${item.score}%`}</span><span className="history-date">{new Date(item.createdAt).toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' })}</span></div>) : <div className="history-empty"><BookOpenCheck size={24} /><strong>Your next step will show up here.</strong><span>Start an interview, save a resume, or run an analysis to begin.</span></div>}</section></div>;
}

export function Profile() {
  const { user, setUser } = useAuth();
  const [form, setForm] = useState({ name: user?.name || '', headline: user?.headline || '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  async function save(event) {
    event.preventDefault(); setBusy(true); setError(''); setSuccess('');
    try { const updated = await send('/auth/me', form, 'PATCH'); setUser(updated); setSuccess('Your profile has been updated.'); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <div className="page-stack"><PageTitle eyebrow="A LITTLE CONTEXT, ON YOUR TERMS" title="Your profile" description="Keep the basics current. Your information stays connected to your private workspace." /><ErrorNote>{error}</ErrorNote><SuccessNote>{success}</SuccessNote><section className="panel profile-panel"><div className="profile-avatar">{user?.name?.slice(0, 1)?.toUpperCase() || 'U'}</div><div className="profile-account"><div className="eyebrow">ACCOUNT DETAILS</div><h2>{user?.email}</h2><p>Your email address is used to sign in and can’t be changed here.</p></div><form onSubmit={save} className="form-stack profile-form"><label>Full name<input value={form.name} minLength="2" maxLength="80" onChange={(e) => setForm({ ...form, name: e.target.value })} required /></label><label>Professional headline <span className="field-hint">Optional</span><input value={form.headline} maxLength="120" onChange={(e) => setForm({ ...form, headline: e.target.value })} placeholder="e.g. Early-career software developer" /></label><button className="button button-primary" disabled={busy}>{busy ? <LoaderCircle className="spin" size={16} /> : <Check size={16} />} Save changes</button></form></section><div className="privacy-note"><BadgeCheck size={18} /><span><strong>Your privacy matters.</strong> Account data and career documents are scoped to your account. AI requests are sent securely from the server.</span></div></div>;
}
