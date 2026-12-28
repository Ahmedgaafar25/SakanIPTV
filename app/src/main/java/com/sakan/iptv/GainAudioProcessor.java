package com.sakan.iptv;

import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Software audio boost in the player's PCM chain.
 *
 * <p>The boost used to rely solely on the device {@code LoudnessEnhancer}, whose support varies
 * by TV box: on some devices creating it fails, the audio session id is 0, or it silently does
 * nothing, so the chosen percent never took effect. Scaling decoded PCM here applies the chosen
 * percent on every device. Samples go through {@link AudioBoost#applyGain} soft clipping so loud
 * content compresses instead of harsh-clipping. Encoded passthrough audio (when the device
 * decodes outside the app) bypasses PCM processing, as with any in-player gain.
 *
 * <p>Always active for PCM formats (gain 100% is an exact copy) so raising the boost
 * mid-playback takes effect immediately without rebuilding the player.
 */
@UnstableApi
final class GainAudioProcessor extends BaseAudioProcessor {
  private volatile float gain = 1f;

  void setPercent(int percent) {
    gain = AudioBoost.gainFactor(percent);
  }

  @Override
  protected AudioProcessor.AudioFormat onConfigure(AudioProcessor.AudioFormat inputAudioFormat) {
    int encoding = inputAudioFormat.encoding;
    if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT)
      return AudioProcessor.AudioFormat.NOT_SET;
    return inputAudioFormat;
  }

  @Override
  public void queueInput(ByteBuffer inputBuffer) {
    if (!inputBuffer.hasRemaining()) return;
    float factor = gain;
    ByteBuffer output = replaceOutputBuffer(inputBuffer.remaining());
    if (factor == 1f) {
      output.put(inputBuffer);
      output.flip();
      return;
    }
    inputBuffer.order(ByteOrder.LITTLE_ENDIAN);
    output.order(ByteOrder.LITTLE_ENDIAN);
    if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
      while (inputBuffer.remaining() >= 4)
        output.putFloat(AudioBoost.applyGain(inputBuffer.getFloat(), factor));
    } else {
      while (inputBuffer.remaining() >= 2) {
        float sample = inputBuffer.getShort() / 32768f;
        float boosted = AudioBoost.applyGain(sample, factor);
        int value = Math.round(boosted * 32767f);
        output.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value)));
      }
    }
    // Any trailing partial frame passes through untouched.
    while (inputBuffer.hasRemaining()) output.put(inputBuffer.get());
    output.flip();
  }
}
