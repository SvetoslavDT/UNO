package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;

import java.io.IOException;

public final class HelpCommand implements Command {

    private final Session session;

    public HelpCommand(Session session) {
        this.session = session;
    }

    @Override
    public void execute() throws IOException {
        session.write("""
            register --username=<username> --password=<password>
            login --username=<username> --password=<password>
            logout
            create-game --number-of-players=<number> --game-id=<game-id>
            list-games --status=<started/ended/available/all>
            join --game-id=<game-id> --display-name=<display-name>
            start
            show-hand
            show-last-card
            show-played-cards
            play --card-id=<card-id>
            play-choose --card-id=<card-id> --color=<red/green/blue/yellow>
            play-plus-four --card-id=<card-id> --color=<color>
            draw
            accept-effect
            spectate
            leave
            summary --game-id=<game-id>
            help
            show-players
            uno
            stop-uno --player=<display-name>
            """);
    }

    @Override
    public CommandType commandType() {
        return CommandType.HELP;
    }
}
