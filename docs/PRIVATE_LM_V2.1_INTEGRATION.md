# YARA 0.4.5 — Private LM integration

## Scope
This integration adds a configurable OpenAI-compatible Private LM server (Ollama, LM Studio, llama.cpp server, vLLM, etc.) alongside Groq, Gemini, and OpenAI.

It does not bundle an on-device inference engine or model into the APK. A separate server must run on a private network or trusted VPN.

## Privacy defaults
- Provider fallback is disabled unless the user enables it.
- When Private LM is primary, fallback to a cloud provider is blocked unless the separate Private-to-cloud setting is explicitly enabled.
- Memory sharing remains independently controlled by the existing memory-sharing setting.
- Private LM API key is optional and stored through Android Keystore-backed encrypted storage.

## Network security
- Debug variant permits HTTP for private LAN testing.
- Release variant denies cleartext HTTP; use HTTPS or a trusted tunnel for release deployments.
- Never expose an Ollama/LM Studio port directly to the public internet.

## Example
- Ollama base URL: `http://192.168.1.20:11434/v1`
- Model: exact installed model tag, e.g. `llama3.2`
- API key: optional

The endpoint must implement OpenAI-compatible `/chat/completions`.

## Not included
The optional LiteRT-LM runtime from the supplied package is not enabled: the archive contains no required AAR or tested model asset. On-device inference is a separate work item and must not be represented as available in this build.
