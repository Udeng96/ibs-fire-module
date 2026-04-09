package com.eseict.ibsmodule;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@Slf4j
public class TcpEventClientTest {
    private static final Charset EUC_KR = Charset.forName("EUC-KR");

    @Test
    void simulateSlowKeepAliveStream() throws Exception {
        // 1️⃣ 실제 파이프 스트림
        PipedOutputStream realOut = new PipedOutputStream();
        PipedInputStream in = new PipedInputStream(realOut, 8192);

        // 2️⃣ close 막는 wrapper — flush만 하고 닫지 않음
        OutputStream out = new FilterOutputStream(realOut) {
            @Override
            public void close() throws IOException {
                flush();
                System.out.println("⚠️ close() 호출 무시됨 — 스트림 유지 중");
            }
        };

        // 3️⃣ 수신 스레드 (TcpEventClient와 동일한 구조)
        Thread receiver = new Thread(() -> {
            try {
                ByteArrayOutputStream packetBuffer = new ByteArrayOutputStream();
                boolean pendingA = false;
                byte[] buffer = new byte[4096];
                int read;

                while ((read = in.read(buffer)) != -1) {
                    log.info("📥 read() = {} bytes", read);

                    for (int i = 0; i < read; i++) {
                        byte b = buffer[i];

                        // KeepAlive 처리
                        if (b == 'A' && packetBuffer.size() == 0) {
                            pendingA = true;
                            log.info("💓 KeepAlive ({})", packetBuffer.size() + 1);
                            continue;
                        }

                        // ‘A’ 다음에 실제 데이터 시작
                        if (pendingA && b != 'A' && packetBuffer.size() == 0) {
                            packetBuffer.write('A');
                            pendingA = false;
                        }

                        packetBuffer.write(b);

                        // 72바이트 패킷 완성 시 처리
                        if (packetBuffer.size() == 72) {
                            byte[] packet = packetBuffer.toByteArray();
                            log.info("🎯 72바이트 패킷 완성됨!");
                            log.info("🧱 HEX: {}", bytesToHex(packet));
                            handlePacket(packet);
                            packetBuffer.reset();
                        }
                    }
                }

                if (packetBuffer.size() > 0) {
                    log.warn("⚠️ EOF 시점에 남은 데이터: {} bytes", packetBuffer.size());
                }
            } catch (Exception e) {
                log.error("수신 스레드 오류", e);
            }
        });

        receiver.start();

        // 4️⃣ 송신 스레드
        Thread sender = new Thread(() -> {
            try {
                // 4회 KeepAlive (A)
                for (int i = 0; i < 4; i++) {
                    out.write('A');
                    out.flush();
                    log.info("송신: A");
                    Thread.sleep(300);
                }

                // 실제 72바이트 NMux 화재 이벤트 패킷 전송
                String hex = "4106190A170E1F240130343031303031303200C8F1B8C1B0FC2035462D3120535400000000000000B0E8B4DCB0A8C1F6B1E200000000000000000000000000B5BFC0DB0000000000";
                byte[] eventPacket = hexStringToByteArray(hex);
                log.info("송신: 이벤트 패킷 전송 준비 ({} bytes)", eventPacket.length);

                // ✅ 한 번에 write + flush → 쪼개지지 않게 전송
                out.write(eventPacket, 0, eventPacket.length);
                out.flush();
                log.info("송신: 이벤트 패킷 전송 완료 ({} bytes)", eventPacket.length);

                // receiver가 읽을 시간 확보
                Thread.sleep(2000);

                // 실제 스트림 종료
                realOut.close();
                log.info("✅ 실제 스트림 종료 (realOut.close())");
            } catch (Exception e) {
                log.error("송신 스레드 오류", e);
            }
        });

        sender.start();

        sender.join();
        receiver.join();
    }

    // 🔹 유틸: Byte → Hex 변환
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }

    // 🔹 유틸: Hex → Byte 변환
    private static byte[] hexStringToByteArray(String s) {
        s = s.replaceAll("\\s+", "");
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2)
            data[i / 2] = (byte) Integer.parseInt(s.substring(i, i + 2), 16);
        return data;
    }

    // 🔹 패킷 파싱 로직 (네 포맷 그대로)
    private void handlePacket(byte[] packet) {
        try {
            String rawHex = bytesToHex(packet);
            log.info("[RAW] :: {}", rawHex);

            int lType = packet[1] & 0xFF;
            byte[] datetimeBytes = Arrays.copyOfRange(packet, 2, 8);
            log.info("dateTimeBytes:{}", datetimeBytes);
            int lOn = packet[8] & 0xFF;

            String panel = new String(Arrays.copyOfRange(packet, 9, 11), StandardCharsets.US_ASCII).trim();
            byte[] mapAddr = Arrays.copyOfRange(packet, 11, 19);
            String mapAddrStr = new String(mapAddr, StandardCharsets.US_ASCII).replace("\0", "").trim();
            log.info("mapAddrStr:{}", mapAddrStr);
            int subPanel = 0, loopNo = 0, repeaterNo = 0, circuitNo = 0;
            if (mapAddrStr.length() >= 7) {
                subPanel   = Integer.parseInt(mapAddrStr.substring(0, 2));
                loopNo     = mapAddrStr.charAt(2) - '0';
                repeaterNo = Integer.parseInt(mapAddrStr.substring(3, 6));
                circuitNo  = mapAddrStr.charAt(6) - '0';
            }

            String area   = new String(Arrays.copyOfRange(packet, 19, 40), EUC_KR).trim();
            String device = new String(Arrays.copyOfRange(packet, 40, 63), EUC_KR).trim();

            log.info("[{}] {} 이벤트 수신 :: 상태 : {}, 수신기 : {} , 중계반 : {}, 루프 : {}, 중계기 : {}, 회로 : {}, AREA : {}, DEVICE : {}",
                    (lType == 6 ? "FIRE" : "CLEAR"), lType,
                    (lOn == 0 ? "해제" : "발생"), panel, subPanel, loopNo, repeaterNo, circuitNo, area, device);
        } catch (Exception e) {
            log.error("[ERROR] Packet PARSE FAILED :: {}", e.getMessage());
        }
    }
}
