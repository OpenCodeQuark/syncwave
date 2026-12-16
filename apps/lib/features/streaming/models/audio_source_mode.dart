enum AudioSourceMode {
  systemAudio('Audio Source', 'Capture system/device audio', true),
  microphone('Microphone', 'Capture directly from the microphone', true),
  systemAudioWithMic(
    'Audio Source + Mic',
    'Mixing two sources is not available yet',
    false,
  );

  const AudioSourceMode(this.label, this.availabilityNote, this.enabled);

  final String label;
  final String availabilityNote;
  final bool enabled;
}
