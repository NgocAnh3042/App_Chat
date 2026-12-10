package com.example.social_network_application.Client.Service;

import com.example.social_network_application.Util.Constants;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.function.Consumer;

public class VoiceRecorderService {

    private volatile boolean isRecording = false;
    private TargetDataLine microphone;
    private Thread recordingThread;
    private AudioFormat activeRecordingFormat;
    private ByteArrayOutputStream audioOutputStream;

    public boolean isRecording() {
        return isRecording;
    }

    public void startRecording() throws LineUnavailableException {
        activeRecordingFormat = openSupportedMicrophone();
        microphone.start();
        audioOutputStream = new ByteArrayOutputStream();
        isRecording = true;
        recordingThread = new Thread(() -> {
            byte[] buffer = new byte[4096];
            while (isRecording) {
                int bytesRead = microphone.read(buffer, 0, buffer.length);
                if (bytesRead > 0) {
                    audioOutputStream.write(buffer, 0, bytesRead);
                }
            }
        });
        recordingThread.setDaemon(true);
        recordingThread.start();
    }

    public byte[] stopRecordingToWavBytes() {
        isRecording = false;
        if (microphone != null) {
            microphone.stop();
            microphone.close();
        }
        if (recordingThread != null) {
            try {
                recordingThread.join(1000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        byte[] pcmData = audioOutputStream != null ? audioOutputStream.toByteArray() : new byte[0];
        try {
            if (audioOutputStream != null) audioOutputStream.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (pcmData.length == 0) {
            return new byte[0];
        }
        AudioFormat formatUsed = activeRecordingFormat != null
                ? activeRecordingFormat
                : new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false);
        try {
            ByteArrayOutputStream wavOut = new ByteArrayOutputStream();
            writeWavHeader(wavOut, pcmData.length, formatUsed);
            wavOut.write(pcmData);
            return wavOut.toByteArray();
        } catch (IOException e) {
            e.printStackTrace();
            return new byte[0];
        }
    }

    public void cancelRecording() {
        isRecording = false;
    }

    public void playAudio(byte[] voiceData, Runnable onComplete, Consumer<Exception> onError) {
        new Thread(() -> {
            try {
                byte[] wavData;
                if (hasRiffHeader(voiceData)) {
                    wavData = voiceData;
                } else {
                    AudioFormat format = new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false);
                    ByteArrayOutputStream wavOutput = new ByteArrayOutputStream();
                    writeWavHeader(wavOutput, voiceData.length, format);
                    wavOutput.write(voiceData);
                    wavData = wavOutput.toByteArray();
                }
                AudioInputStream audioStream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wavData));
                DataLine.Info info = new DataLine.Info(Clip.class, audioStream.getFormat());
                Clip clip = (Clip) AudioSystem.getLine(info);
                clip.open(audioStream);
                clip.addLineListener(lineEvent -> {
                    if (lineEvent.getType() == LineEvent.Type.STOP) {
                        clip.close();
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    }
                });
                clip.start();
                audioStream.close();
            } catch (Exception e) {
                if (onError != null) {
                    onError.accept(e);
                }
                e.printStackTrace();
            }
        }).start();
    }

    private AudioFormat openSupportedMicrophone() throws LineUnavailableException {
        AudioFormat[] candidates = {
                new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false),
                new AudioFormat(16000, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false),
                new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, 2, true, false)
        };
        LineUnavailableException lastError = null;
        for (AudioFormat fmt : candidates) {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
            if (AudioSystem.isLineSupported(info)) {
                try {
                    microphone = (TargetDataLine) AudioSystem.getLine(info);
                    microphone.open(fmt);
                    return fmt;
                } catch (LineUnavailableException e) {
                    lastError = e;
                }
            }
        }
        if (lastError != null) throw lastError;
        throw new LineUnavailableException("Không tìm thấy micro hỗ trợ ghi âm.");
    }

    private boolean hasRiffHeader(byte[] data) {
        return data != null && data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F';
    }

    private void writeWavHeader(ByteArrayOutputStream out, int dataLength, AudioFormat format) throws IOException {
        int sampleRate = (int) format.getSampleRate();
        int channels = format.getChannels();
        int bitsPerSample = format.getSampleSizeInBits();
        int byteRate = sampleRate * channels * bitsPerSample / 8;
        int blockAlign = channels * bitsPerSample / 8;
        out.write(new byte[]{'R', 'I', 'F', 'F'});
        out.write(intToByteArray(36 + dataLength), 0, 4);
        out.write(new byte[]{'W', 'A', 'V', 'E'});
        out.write(new byte[]{'f', 'm', 't', ' '});
        out.write(intToByteArray(16), 0, 4);
        out.write(shortToByteArray((short) 1), 0, 2);
        out.write(shortToByteArray((short) channels), 0, 2);
        out.write(intToByteArray(sampleRate), 0, 4);
        out.write(intToByteArray(byteRate), 0, 4);
        out.write(shortToByteArray((short) blockAlign), 0, 2);
        out.write(shortToByteArray((short) bitsPerSample), 0, 2);
        out.write(new byte[]{'d', 'a', 't', 'a'});
        out.write(intToByteArray(dataLength), 0, 4);
    }

    private byte[] intToByteArray(int value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF),
                (byte) ((value >> 16) & 0xFF),
                (byte) ((value >> 24) & 0xFF)
        };
    }

    private byte[] shortToByteArray(short value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF)
        };
    }
}
