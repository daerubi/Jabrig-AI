package ai.jabrig.telegram;

public record Update(long updateId, long chatId, String text, String photoPath) {
}
