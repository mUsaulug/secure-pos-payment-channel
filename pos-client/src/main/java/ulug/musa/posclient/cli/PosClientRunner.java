package ulug.musa.posclient.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import ulug.musa.common.model.ErrorResponse;
import ulug.musa.common.model.PaymentRequest;
import ulug.musa.common.model.PaymentResponse;
import ulug.musa.common.model.TxnType;
import ulug.musa.common.security.CanonicalMessageBuilder;
import ulug.musa.common.security.HmacUtil;
import ulug.musa.common.security.SecurityHeaders;
import ulug.musa.common.util.NonceGenerator;
import ulug.musa.common.util.TimeUtil;
import ulug.musa.posclient.config.PosClientProperties;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.util.UUID;

@Component
public class PosClientRunner implements ApplicationRunner {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final PosClientProperties props;

    private final String hmacSecret;
    private final Charset hmacCharset;

    public PosClientRunner(
            WebClient webClient,
            ObjectMapper objectMapper,
            PosClientProperties props,
            @Value("${security.hmac.secret}") String hmacSecret,
            @Value("${security.hmac.charset:UTF-8}") String charsetName
    ) {
        this.webClient = webClient;
        this.objectMapper = objectMapper;
        this.props = props;
        this.hmacSecret = hmacSecret;
        this.hmacCharset = Charset.forName(charsetName);
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String mode = opt(args, "mode", "pay").toLowerCase();

        switch (mode) {
            case "ping" -> doPing();
            case "echo" -> doEcho(args);
            case "pay" -> doPay(args);
            default -> {
                System.out.println("Bilinmeyen mode: " + mode);
                System.out.println("Kullanım: --mode=ping | --mode=echo --text=selam | --mode=pay --txnType=AUTH --amount=150.00 --currency=TRY --panToken=tok_x");
            }
        }
    }

    private void doPing() {
        String body = webClient.get()
                .uri("/ping")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        System.out.println("PING => " + body);
    }

    private void doEcho(ApplicationArguments args) {
        String terminalId = opt(args, "terminalId", props.getTerminalId());
        String text = mustOpt(args, "text");

        String nonce = NonceGenerator.generate();
        long ts = TimeUtil.nowEpochSeconds();

        String headerSig = HmacUtil.sign(
                hmacSecret,
                CanonicalMessageBuilder.buildForHeaders(terminalId, nonce, ts, text),
                hmacCharset
        );

        String resp = webClient.post()
                .uri("/api/echo")
                .contentType(MediaType.TEXT_PLAIN)
                .header(SecurityHeaders.TERMINAL_ID, terminalId)
                .header(SecurityHeaders.NONCE, nonce)
                .header(SecurityHeaders.TIMESTAMP, String.valueOf(ts))
                .header(SecurityHeaders.SIGNATURE, headerSig)
                .bodyValue(text)
                .exchangeToMono(r -> r.bodyToMono(String.class))
                .block();

        System.out.println("ECHO => " + resp);
    }

    private void doPay(ApplicationArguments args) throws Exception {
        String terminalId = opt(args, "terminalId", props.getTerminalId());
        String txnTypeStr = opt(args, "txnType", "AUTH").toUpperCase();
        String amountStr = mustOpt(args, "amount");
        String currency = opt(args, "currency", props.getDefaultCurrency());
        String panToken = opt(args, "panToken", props.getDefaultPanToken());

        String traceId = opt(args, "traceId", UUID.randomUUID().toString());
        String idemKey = opt(args, "idempotencyKey", UUID.randomUUID().toString());

        TxnType txnType = TxnType.valueOf(txnTypeStr);
        BigDecimal amount = new BigDecimal(amountStr);

        String nonce = NonceGenerator.generate();
        long ts = TimeUtil.nowEpochSeconds();

        PaymentRequest req = new PaymentRequest();
        req.setTerminalId(terminalId);
        req.setTraceId(traceId);
        req.setTxnType(txnType);
        req.setAmount(amount);
        req.setCurrency(currency);
        req.setPanToken(panToken);
        req.setTimestamp(ts);
        req.setNonce(nonce);
        req.setIdempotencyKey(idemKey);
        req.setKeyVersion(props.getKeyVersion());

        // Body signature (PaymentRequest.signature)
        String bodySig = HmacUtil.sign(
                hmacSecret,
                CanonicalMessageBuilder.buildForSignature(req),
                hmacCharset
        );
        req.setSignature(bodySig);

        // JSON string'ini biz üretelim ki header imzası birebir tutsun
        String bodyJson = objectMapper.writeValueAsString(req);

        // Header signature
        String headerSig = HmacUtil.sign(
                hmacSecret,
                CanonicalMessageBuilder.buildForHeaders(terminalId, nonce, ts, bodyJson),
                hmacCharset
        );

        String raw = webClient.post()
                .uri("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .header(SecurityHeaders.TERMINAL_ID, terminalId)
                .header(SecurityHeaders.NONCE, nonce)
                .header(SecurityHeaders.TIMESTAMP, String.valueOf(ts))
                .header(SecurityHeaders.SIGNATURE, headerSig)
                .bodyValue(bodyJson)
                .exchangeToMono(r -> r.bodyToMono(String.class))
                .block();

        // Cevap JSON: PaymentResponse veya ErrorResponse olabilir → ikisini de dene
        try {
            PaymentResponse pr = objectMapper.readValue(raw, PaymentResponse.class);
            System.out.println("PAYMENT OK => traceId=" + pr.getTraceId()
                    + " approved=" + pr.isApproved()
                    + " code=" + pr.getResponseCode()
                    + " authCode=" + pr.getAuthCode()
                    + " rrn=" + pr.getRrn()
                    + " msg=" + pr.getMessage());
        } catch (Exception parse1) {
            ErrorResponse er = objectMapper.readValue(raw, ErrorResponse.class);
            System.out.println("PAYMENT ERR => status=" + er.getStatus()
                    + " code=" + er.getCode()
                    + " msg=" + er.getMessage()
                    + " ts=" + er.getTimestamp());
        }
    }

    private static String opt(ApplicationArguments args, String key, String def) {
        if (!args.containsOption(key)) return def;
        var values = args.getOptionValues(key);
        if (values == null || values.isEmpty()) return def;
        return values.get(0);
    }

    private static String mustOpt(ApplicationArguments args, String key) {
        String v = opt(args, key, null);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException("Eksik argüman: --" + key + "=...");
        }
        return v;
    }
}
