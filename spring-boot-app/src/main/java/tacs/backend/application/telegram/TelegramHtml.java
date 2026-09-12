package tacs.backend.application.telegram;

public final class TelegramHtml {

	private TelegramHtml() {
	}

	public static String escape(String value) {
		if (value == null) {
			return "";
		}
		return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	public static String truncatedTitle(String title) {
		String name = title == null ? "" : title.strip();
		if (name.length() > 32) {
			name = name.substring(0, 31) + "…";
		}
		return name;
	}
}
