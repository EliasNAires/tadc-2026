package tacs.backend.application.telegram.command;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import tacs.backend.application.telegram.TelegramBotCommand;

@Component
public class TelegramCommandCatalog {

	private final List<TelegramCommand> commands;

	public TelegramCommandCatalog(List<TelegramCommand> commands) {
		this.commands = List.copyOf(commands);
	}

	public List<TelegramBotCommand> menu() {
		return commands.stream()
			.filter(TelegramCommand::appearsInMenu)
			.map(TelegramCommand::toMenuItem)
			.toList();
	}

	public Optional<TelegramCommand> findSlash(String name) {
		return commands.stream()
			.filter(TelegramCommand::appearsInMenu)
			.filter(command -> command.name().equals(name))
			.findFirst();
	}

	public Optional<TelegramCommand> findCallback(String data) {
		return commands.stream()
			.filter(command -> command.handlesCallback(data))
			.findFirst();
	}
}
