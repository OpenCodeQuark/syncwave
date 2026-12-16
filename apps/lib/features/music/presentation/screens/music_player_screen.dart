import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../../shared/widgets/primary_scaffold.dart';
import '../../../../shared/widgets/section_card.dart';

/// Android's document picker grants access only to files explicitly selected
/// by the user. The HTTPS field is for direct audio/Internet radio URLs.
class MusicPlayerScreen extends StatefulWidget {
  const MusicPlayerScreen({super.key});

  @override
  State<MusicPlayerScreen> createState() => _MusicPlayerScreenState();
}

class _MusicPlayerScreenState extends State<MusicPlayerScreen> {
  static const _channel = MethodChannel(
    'org.opencodequark.syncwave/music_player',
  );
  final _urlController = TextEditingController();
  Timer? _ticker;
  Map<String, dynamic> _status = <String, dynamic>{};
  bool _busy = false;
  String? _error;
  double? _seekPreview;

  @override
  void initState() {
    super.initState();
    if (defaultTargetPlatform == TargetPlatform.android) {
      _refresh();
      _ticker = Timer.periodic(const Duration(seconds: 1), (_) => _refresh());
    }
  }

  @override
  void dispose() {
    _ticker?.cancel();
    _urlController.dispose();
    super.dispose();
  }

  Future<void> _refresh() async {
    if (_busy) return;
    try {
      final status = await _channel.invokeMapMethod<String, dynamic>(
        'getStatus',
      );
      if (mounted && status != null) setState(() => _status = status);
    } catch (_) {
      // The native player is optional on desktop and in widget tests.
    }
  }

  Future<void> _run(String action, [Map<String, dynamic>? args]) async {
    if (_busy) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final result = await _channel.invokeMapMethod<String, dynamic>(
        action,
        args,
      );
      if (mounted && result != null) setState(() => _status = result);
    } on PlatformException catch (error) {
      if (mounted) {
        setState(() => _error = error.message ?? 'Audio playback failed.');
      }
    } catch (_) {
      if (mounted) {
        setState(() => _error = 'Unable to control audio playback.');
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
    await _refresh();
  }

  Future<void> _playUrl() async {
    final url = _urlController.text.trim();
    final uri = Uri.tryParse(url);
    if (uri == null || uri.scheme != 'https' || uri.host.isEmpty) {
      setState(() => _error = 'Use a direct HTTPS audio stream URL.');
      return;
    }
    await _run('playUrl', {'url': url});
  }

  String _clock(int milliseconds) {
    final seconds = (milliseconds ~/ 1000).clamp(0, 359999);
    final minutes = seconds ~/ 60;
    final rest = (seconds % 60).toString().padLeft(2, '0');
    return '$minutes:$rest';
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    final supported = defaultTargetPlatform == TargetPlatform.android;
    final hasTrack = _status['hasTrack'] == true;
    final playing = _status['isPlaying'] == true;
    final position = ((_status['positionMs'] as num?)?.toDouble() ?? 0).clamp(
      0.0,
      double.infinity,
    ).toDouble();
    final duration = ((_status['durationMs'] as num?)?.toDouble() ?? 0).clamp(
      0.0,
      double.infinity,
    ).toDouble();
    final maxPosition = duration > 0 ? duration : 1.0;

    return PrimaryScaffold(
      title: 'Music Player',
      child: ListView(
        children: [
          SectionCard(
            title: 'Now Playing',
            subtitle: 'Local music and direct HTTPS audio streams.',
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              spacing: 12,
              children: [
                Icon(Icons.album_rounded, size: 64, color: colors.primary),
                Text(
                  hasTrack
                      ? (_status['title']?.toString() ?? 'Audio')
                      : 'No track selected',
                  textAlign: TextAlign.center,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                Slider(
                  value: (_seekPreview ?? position)
                      .clamp(0.0, maxPosition)
                      .toDouble(),
                  max: maxPosition,
                  onChanged: hasTrack && duration > 0 && !_busy
                      ? (value) => setState(() => _seekPreview = value)
                      : null,
                  onChangeEnd: (value) {
                    setState(() => _seekPreview = null);
                    _run('seekTo', {'positionMs': value.round()});
                  },
                ),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(_clock((_seekPreview ?? position).toInt())),
                    Text(_clock(duration.toInt())),
                  ],
                ),
                Row(
                  mainAxisAlignment: MainAxisAlignment.center,
                  spacing: 12,
                  children: [
                    OutlinedButton.icon(
                      onPressed: supported && hasTrack && !_busy
                          ? () => _run('stop')
                          : null,
                      icon: const Icon(Icons.stop_rounded),
                      label: const Text('Stop'),
                    ),
                    FilledButton.icon(
                      onPressed: supported && hasTrack && !_busy
                          ? () => _run('togglePlayback')
                          : null,
                      icon: Icon(
                        playing
                            ? Icons.pause_rounded
                            : Icons.play_arrow_rounded,
                      ),
                      label: Text(playing ? 'Pause' : 'Play'),
                    ),
                  ],
                ),
                if (_busy) const LinearProgressIndicator(),
                if (_error != null)
                  Text(
                    _error!,
                    style: TextStyle(color: colors.error),
                    textAlign: TextAlign.center,
                  ),
              ],
            ),
          ),
          const SizedBox(height: 12),
          SectionCard(
            title: 'Choose Audio',
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              spacing: 12,
              children: [
                FilledButton.tonalIcon(
                  onPressed: supported && !_busy
                      ? () => _run('pickAudio')
                      : null,
                  icon: const Icon(Icons.folder_open_rounded),
                  label: const Text('Choose a music file'),
                ),
                TextField(
                  controller: _urlController,
                  enabled: supported && !_busy,
                  keyboardType: TextInputType.url,
                  autocorrect: false,
                  decoration: const InputDecoration(
                    labelText: 'Direct HTTPS audio URL',
                    hintText: 'https://example.org/audio.mp3',
                    prefixIcon: Icon(Icons.link_rounded),
                  ),
                  onSubmitted: (_) => _playUrl(),
                ),
                OutlinedButton.icon(
                  onPressed: supported && !_busy ? _playUrl : null,
                  icon: const Icon(Icons.wifi_tethering_rounded),
                  label: const Text('Play online stream'),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),
          SectionCard(
            title: 'Share your audio',
            child: const Text(
              'Start a broadcast from Home, choose System Audio, and share the '
              'room link or QR code. The music player can continue playing '
              'while you navigate between screens. Some protected audio cannot '
              'be captured by Android; test capture on your own device.',
            ),
          ),
          if (!supported)
            const Padding(
              padding: EdgeInsets.only(top: 12),
              child: Text(
                'Native music playback is currently available on Android only.',
              ),
            ),
        ],
      ),
    );
  }
}
