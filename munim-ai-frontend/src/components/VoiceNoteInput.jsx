import { useEffect, useRef, useState } from 'react';
import { api, USE_MOCK } from '../services/api';
import StatusBadge from './StatusBadge';

// Chrome / Edge only. Gives a live transcript while recording.
const SpeechRecognitionApi =
  typeof window !== 'undefined' ? window.SpeechRecognition || window.webkitSpeechRecognition : null;

const MAX_SECONDS = 60;
const MAX_BYTES = 16 * 1024 * 1024; // WhatsApp audio limit
const newMessageId = () => `wamid.${Date.now()}`;

export default function VoiceNoteInput({ sender, onSent }) {
  const [lang, setLang] = useState('hi-IN');
  const [recording, setRecording] = useState(false);
  const [seconds, setSeconds] = useState(0);
  const [audio, setAudio] = useState(null); // { blob, url, fileName, durationSec }
  const [transcript, setTranscript] = useState('');
  const [warning, setWarning] = useState('');
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);
  const [lastSent, setLastSent] = useState(null);

  const recorderRef = useRef(null);
  const recognitionRef = useRef(null);
  const streamRef = useRef(null);
  const chunksRef = useRef([]);
  const timerRef = useRef(null);
  const secondsRef = useRef(0);

  // stop mic + timers when leaving the page
  useEffect(
    () => () => {
      clearInterval(timerRef.current);
      recognitionRef.current?.abort();
      streamRef.current?.getTracks().forEach((t) => t.stop());
    },
    [],
  );

  // free the old preview URL whenever the audio changes
  useEffect(
    () => () => {
      if (audio?.url) URL.revokeObjectURL(audio.url);
    },
    [audio],
  );

  function stopRecording() {
    clearInterval(timerRef.current);
    if (recorderRef.current?.state === 'recording') recorderRef.current.stop();
    recognitionRef.current?.stop();
    recognitionRef.current = null;
    setRecording(false);
  }

  async function startRecording() {
    setWarning('');
    setResult(null);
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      setWarning('This browser cannot record audio. Upload a file instead.');
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      chunksRef.current = [];

      const recorder = new MediaRecorder(stream);
      recorder.ondataavailable = (e) => {
        if (e.data.size) chunksRef.current.push(e.data);
      };
      recorder.onstop = () => {
        const type = recorder.mimeType || 'audio/webm';
        const blob = new Blob(chunksRef.current, { type });
        const ext = type.includes('ogg') ? 'ogg' : type.includes('mp4') ? 'm4a' : 'webm';
        setAudio({
          blob,
          url: URL.createObjectURL(blob),
          fileName: `voice-note-${Date.now()}.${ext}`,
          durationSec: secondsRef.current,
        });
        stream.getTracks().forEach((t) => t.stop());
      };
      recorder.start();
      recorderRef.current = recorder;

      setAudio(null);
      setTranscript('');
      secondsRef.current = 0;
      setSeconds(0);
      timerRef.current = setInterval(() => {
        secondsRef.current += 1;
        setSeconds(secondsRef.current);
        if (secondsRef.current >= MAX_SECONDS) stopRecording();
      }, 1000);

      if (SpeechRecognitionApi) {
        const rec = new SpeechRecognitionApi();
        rec.lang = lang;
        rec.continuous = true;
        rec.interimResults = true;
        rec.onresult = (event) => {
          const text = Array.from(event.results)
            .map((r) => r[0].transcript)
            .join(' ')
            .trim();
          setTranscript(text);
        };
        rec.onerror = (e) => {
          if (e.error !== 'aborted' && e.error !== 'no-speech') {
            setWarning(`Live transcription error (${e.error}). You can type the transcript instead.`);
          }
        };
        rec.start();
        recognitionRef.current = rec;
      }

      setRecording(true);
    } catch (e) {
      setWarning(e.name === 'NotAllowedError' ? 'Microphone permission was denied.' : e.message);
    }
  }

  function handleFile(e) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    const looksLikeAudio =
      file.type.startsWith('audio/') || /\.(ogg|opus|mp3|m4a|wav|webm|aac)$/i.test(file.name);
    if (!looksLikeAudio) {
      setWarning('Please choose an audio file (.ogg, .opus, .mp3, .m4a, .wav, .webm).');
      return;
    }
    if (file.size > MAX_BYTES) {
      setWarning('File is larger than 16 MB (the WhatsApp limit).');
      return;
    }
    setWarning('');
    setResult(null);
    setTranscript('');
    setAudio({ blob: file, url: URL.createObjectURL(file), fileName: file.name, durationSec: null });
  }

  async function send(payload) {
    if (!payload?.blob) {
      setWarning('Record or upload a voice note first.');
      return;
    }
    if (USE_MOCK && !payload.transcript.trim()) {
      setWarning("Mock mode can't transcribe audio. Type what the voice note says in the transcript box.");
      return;
    }
    setBusy(true);
    setWarning('');
    try {
      const res = await api.simulateAudio({ ...payload, from: sender.trim(), transcript: payload.transcript.trim() });
      setLastSent(payload);
      setResult(res ?? { status: 'SENT', message: 'Voice note sent to backend' });
      setAudio(null);
      setTranscript('');
      onSent?.();
    } catch (e) {
      setResult({ status: 'FAILED', message: e.message });
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card">
      <h2>Simulate voice note</h2>
      <p className="muted small">
        {USE_MOCK
          ? 'Mock mode: your browser turns speech into text, then the mock backend reads it.'
          : 'Audio is uploaded to POST /api/webhooks/fixture/audio and transcribed by Whisper on the backend.'}
      </p>

      <div className="voice-controls">
        <select className="select select-sm" value={lang} disabled={recording} onChange={(e) => setLang(e.target.value)}>
          <option value="hi-IN">Hindi / Hinglish</option>
          <option value="en-IN">English (India)</option>
        </select>

        {recording ? (
          <button className="btn btn-danger" onClick={stopRecording}>
            <span className="rec-dot" /> Stop ({seconds}s)
          </button>
        ) : (
          <button className="btn btn-primary" disabled={busy} onClick={startRecording}>
            ● Record
          </button>
        )}

        <label className={`btn btn-ghost ${recording || busy ? 'btn-disabled' : ''}`}>
          Upload audio
          <input type="file" accept="audio/*,.ogg,.opus" hidden disabled={recording || busy} onChange={handleFile} />
        </label>
      </div>

      {!SpeechRecognitionApi && (
        <p className="muted small">Live transcription needs Chrome or Edge. You can type the transcript instead.</p>
      )}

      {audio && <audio className="audio-preview" controls src={audio.url} />}

      {(audio || recording) && (
        <label className="field">
          <span>
            Transcript {USE_MOCK ? '(required in mock mode, edit if wrong)' : '(optional hint for backend)'}
          </span>
          <textarea
            rows={2}
            value={transcript}
            placeholder={recording ? 'Listening…' : 'e.g. रमेश को 500 उधार दिए'}
            onChange={(e) => {
              setTranscript(e.target.value);
              setWarning('');
            }}
          />
        </label>
      )}

      {warning && <p className="error-text">{warning}</p>}

      <div className="btn-row">
        <button
          className="btn btn-primary"
          disabled={busy || recording || !audio}
          onClick={() =>
            send({
              messageId: newMessageId(),
              blob: audio.blob,
              fileName: audio.fileName,
              durationSec: audio.durationSec,
              transcript,
              language: lang,
            })
          }
        >
          {busy ? 'Sending…' : 'Send voice note'}
        </button>
        <button
          className="btn btn-ghost"
          disabled={busy || recording || !lastSent}
          title="Sends the last voice note again with the same message ID"
          onClick={() => send(lastSent)}
        >
          Replay last (duplicate test)
        </button>
      </div>

      {result && (
        <div className="sim-result">
          <StatusBadge status={result.status} />
          <span>{result.message}</span>
        </div>
      )}
    </section>
  );
}