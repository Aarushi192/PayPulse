package paypulse.util;

import paypulse.model.FraudFlag;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FileService {
    public static final String LOG_FILE = "fraud_log.txt";

    // Append mode (true): purani lines delete nahi hoti. try-with-resources se file auto-close.
    public static void logFlag(FraudFlag f) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(LOG_FILE, true))) {
            pw.println(LocalDateTime.now() + " | txn=" + f.getTransactionId()
                    + " | risk=" + f.getRiskScore() + " | " + f.getReason());
        }
    }

    public static void logAll(List<FraudFlag> flags) throws IOException {
        for (FraudFlag f : flags) logFlag(f);
    }

    // Log file padhna: BufferedReader line-by-line
    public static List<String> readLog() throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(LOG_FILE))) {
            String line;
            while ((line = br.readLine()) != null) lines.add(line);
        }
        return lines;
    }
}
