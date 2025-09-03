package src;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.math.BigInteger;
import java.util.*;
import java.util.Map.Entry;

public class Main {
    static class Share {
        BigInteger x;
        BigInteger y;
    }

    static class Fraction {
        BigInteger num; // numerator (can be negative)
        BigInteger den; // denominator (always positive)

        Fraction(BigInteger n, BigInteger d) {
            if (d.signum() == 0) throw new ArithmeticException("Zero denominator");
            if (d.signum() < 0) { n = n.negate(); d = d.negate(); }
            BigInteger g = n.gcd(d);
            if (!g.equals(BigInteger.ONE)) { 
                n = n.divide(g); 
                d = d.divide(g); 
            }
            this.num = n;
            this.den = d;
        }

        static Fraction of(BigInteger n) {
            return new Fraction(n, BigInteger.ONE);
        }

        Fraction mul(Fraction o) {
            return new Fraction(this.num.multiply(o.num), this.den.multiply(o.den));
        }

        Fraction add(Fraction o) {
            BigInteger n = this.num.multiply(o.den).add(o.num.multiply(this.den));
            BigInteger d = this.den.multiply(o.den);
            return new Fraction(n, d);
        }
    }

    public static void main(String[] args) throws Exception {
        // Take path from args or default
        String path = args.length > 0 ? args[0] : "test1.json";

        ObjectMapper mapper = new ObjectMapper();
        Map<String, Object> root = mapper.readValue(new File(path), new TypeReference<Map<String, Object>>() {});
        
        // Extract metadata
        Map<String, Object> keys = (Map<String, Object>) root.get("keys");
        int n = ((Number) keys.get("n")).intValue();
        int k = ((Number) keys.get("k")).intValue();

        // Collect shares
        List<Share> shares = new ArrayList<>();
        for (Entry<String, Object> e : root.entrySet()) {
            String key = e.getKey();
            if (key.equals("keys")) continue; // skip metadata

            Object value = e.getValue();
            if (!(value instanceof Map)) continue;
            Map<String, Object> obj = (Map<String, Object>) value;

            if (obj.get("base") == null || obj.get("value") == null) {
                continue; // skip invalid entries
            }

            int base = Integer.parseInt((String) obj.get("base"));
            String val = (String) obj.get("value");

            // Convert to BigInteger
            BigInteger y = new BigInteger(val.toLowerCase(), base);

            Share s = new Share();
            s.x = new BigInteger(key);
            s.y = y;
            shares.add(s);
        }

        // Need at least k shares
        shares.sort(Comparator.comparing(a -> a.x));
        if (shares.size() < k) {
            System.err.println("Not enough shares available.");
            return;
        }

        List<Share> S = shares.subList(0, k);

        // Lagrange interpolation at x=0
        Fraction c = Fraction.of(BigInteger.ZERO);
        for (int i = 0; i < k; i++) {
            Share si = S.get(i);
            Fraction term = Fraction.of(si.y);
            for (int j = 0; j < k; j++) {
                if (i == j) continue;
                Share sj = S.get(j);
                Fraction factor = new Fraction(sj.x.negate(), si.x.subtract(sj.x));
                term = term.mul(factor);
            }
            c = c.add(term);
        }

        // Reduce fraction to integer
        if (!c.den.equals(BigInteger.ONE)) {
            if (!c.num.mod(c.den).equals(BigInteger.ZERO)) {
                throw new RuntimeException("Secret is not an integer (invalid input data).");
            }
            c = new Fraction(c.num.divide(c.den), BigInteger.ONE);
        }

        // Final secret
        System.out.println(c.num.toString());
    }
}
