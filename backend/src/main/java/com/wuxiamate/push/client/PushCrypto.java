package com.wuxiamate.push.client;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** 웹 푸시 표준의 본문 암호화(RFC 8291)와 서버 인증 서명(RFC 8292) */
final class PushCrypto {

	private static final int KEY_LENGTH = 32;
	private static final int PUBLIC_KEY_LENGTH = 65;
	private static final int AUTH_LENGTH = 16;
	private static final int RECORD_SIZE = 4096;
	private static final SecureRandom RANDOM = new SecureRandom();

	private PushCrypto() {
	}

	// ------------------------------------------------------------
	// 1. 본문 암호화
	// ------------------------------------------------------------

	/** 1. 메시지마다 새 키와 난수를 만들어 받는 기기만 풀 수 있게 암호화 */
	static byte[] encrypt(byte[] message, String p256dh, String auth) throws GeneralSecurityException {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
		generator.initialize(new ECGenParameterSpec("secp256r1"));
		byte[] salt = new byte[16];
		RANDOM.nextBytes(salt);
		return encrypt(message, decode(p256dh), decode(auth), generator.generateKeyPair(), salt);
	}

	/**
	 * 정해진 키와 난수로 암호화
	 * 1. 기기 공개 키와 서버 임시 키로 공유 비밀 계산
	 * 2. 공유 비밀과 기기 인증 값으로 암호화 키와 초기값 유도
	 * 3. 난수·레코드 크기·서버 공개 키를 앞에 붙인 aes128gcm 본문 반환
	 */
	static byte[] encrypt(byte[] message, byte[] receiver, byte[] auth, KeyPair sender, byte[] salt)
			throws GeneralSecurityException {
		byte[] senderPublic = encode((ECPublicKey) sender.getPublic());
		KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
		agreement.init(sender.getPrivate());
		agreement.doPhase(publicKey(receiver), true);
		byte[] input = derive(auth, agreement.generateSecret(),
				concat(ascii("WebPush: info\0"), receiver, senderPublic), KEY_LENGTH);
		byte[] key = derive(salt, input, ascii("Content-Encoding: aes128gcm\0"), 16);
		byte[] nonce = derive(salt, input, ascii("Content-Encoding: nonce\0"), 12);
		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
		byte[] header = ByteBuffer.allocate(21).put(salt).putInt(RECORD_SIZE).put((byte) senderPublic.length).array();
		return concat(header, senderPublic, cipher.doFinal(concat(message, new byte[] { 2 })));
	}

	/** 1. HKDF-SHA256으로 한 블록 이하의 키 유도 */
	private static byte[] derive(byte[] salt, byte[] input, byte[] info, int length) throws GeneralSecurityException {
		return Arrays.copyOf(hmac(hmac(salt, input), concat(info, new byte[] { 1 })), length);
	}

	private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(key, "HmacSHA256"));
		return mac.doFinal(data);
	}

	// ------------------------------------------------------------
	// 2. 서버 인증
	// ------------------------------------------------------------

	/** 1. 보낼 서버 주소와 만료 시각에 서명한 인증 헤더 작성 */
	static String authorization(String audience, String subject, Instant expiresAt, String publicKey, PrivateKey key)
			throws GeneralSecurityException {
		String header = encode(ascii("{\"typ\":\"JWT\",\"alg\":\"ES256\"}"));
		String claims = encode(ascii("{\"aud\":\"" + audience + "\",\"exp\":" + expiresAt.getEpochSecond()
				+ ",\"sub\":\"" + subject + "\"}"));
		Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
		signature.initSign(key);
		signature.update(ascii(header + "." + claims));
		return "vapid t=" + header + "." + claims + "." + encode(signature.sign()) + ", k=" + publicKey;
	}

	// ------------------------------------------------------------
	// 3. 키 변환
	// ------------------------------------------------------------

	/** 1. 기기의 공개 키와 인증 값이 올바른 형식이고 곡선 위의 점인지 확인 */
	static boolean valid(String p256dh, String auth) {
		try {
			byte[] key = decode(p256dh);
			if (key.length != PUBLIC_KEY_LENGTH || key[0] != 4 || decode(auth).length != AUTH_LENGTH) return false;
			ECPoint point = point(key);
			BigInteger prime = ((ECFieldFp) parameters().getCurve().getField()).getP();
			BigInteger x = point.getAffineX();
			BigInteger y = point.getAffineY();
			BigInteger right = x.pow(3).add(parameters().getCurve().getA().multiply(x))
					.add(parameters().getCurve().getB()).mod(prime);
			return x.compareTo(prime) < 0 && y.compareTo(prime) < 0 && y.pow(2).mod(prime).equals(right);
		} catch (IllegalArgumentException | GeneralSecurityException exception) {
			return false;
		}
	}

	static PrivateKey privateKey(String value) throws GeneralSecurityException {
		return KeyFactory.getInstance("EC")
				.generatePrivate(new ECPrivateKeySpec(new BigInteger(1, decode(value)), parameters()));
	}

	static ECPublicKey publicKey(byte[] value) throws GeneralSecurityException {
		return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point(value), parameters()));
	}

	private static ECPoint point(byte[] value) {
		return new ECPoint(new BigInteger(1, Arrays.copyOfRange(value, 1, 1 + KEY_LENGTH)),
				new BigInteger(1, Arrays.copyOfRange(value, 1 + KEY_LENGTH, PUBLIC_KEY_LENGTH)));
	}

	private static ECParameterSpec parameters() throws GeneralSecurityException {
		AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
		parameters.init(new ECGenParameterSpec("secp256r1"));
		return parameters.getParameterSpec(ECParameterSpec.class);
	}

	private static byte[] encode(ECPublicKey key) {
		return concat(new byte[] { 4 }, fixed(key.getW().getAffineX()), fixed(key.getW().getAffineY()));
	}

	/** 1. 부호 바이트를 빼고 앞을 0으로 채워 32바이트로 맞춤 */
	private static byte[] fixed(BigInteger value) {
		byte[] bytes = value.toByteArray();
		byte[] result = new byte[KEY_LENGTH];
		int length = Math.min(bytes.length, KEY_LENGTH);
		System.arraycopy(bytes, bytes.length - length, result, KEY_LENGTH - length, length);
		return result;
	}

	private static byte[] decode(String value) {
		return Base64.getUrlDecoder().decode(value);
	}

	private static String encode(byte[] value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
	}

	private static byte[] ascii(String value) {
		return value.getBytes(StandardCharsets.US_ASCII);
	}

	private static byte[] concat(byte[]... parts) {
		var output = new ByteArrayOutputStream();
		for (byte[] part : parts) output.writeBytes(part);
		return output.toByteArray();
	}
}
