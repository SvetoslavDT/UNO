package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.command.exceptions.InvalidPassword;
import bg.sofia.uni.fmi.mjt.uno.command.exceptions.NoSuchGameExists;
import bg.sofia.uni.fmi.mjt.uno.command.exceptions.PlayerAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.command.exceptions.PlayerDoesNotExist;
import bg.sofia.uni.fmi.mjt.uno.exception.CardIdException;
import bg.sofia.uni.fmi.mjt.uno.exception.GameMakerMissing;
import bg.sofia.uni.fmi.mjt.uno.exception.InvalidGameStatusForAction;
import bg.sofia.uni.fmi.mjt.uno.exception.MaximumNumberOfPlayersReached;
import bg.sofia.uni.fmi.mjt.uno.exception.NotEnoughPlayersInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.NumberOfPlayersError;
import bg.sofia.uni.fmi.mjt.uno.exception.PendingEffectNotAccepted;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInTurn;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerWithThatUsernameAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.exception.WrongInGameAction;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.repositories.exceptions.GameAlreadyExists;
import bg.sofia.uni.fmi.mjt.uno.repositories.exceptions.PlayerAlreadyExists;

import java.io.IOException;

public class HelpCommand implements Command {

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
            show-players
            play --card-id=<card-id>
            play-choose --card-id=<card-id> --color=<red/green/blue/yellow>
            play-plus-four --card-id=<card-id> --color=<color>
            draw
            accept-effect
            spectate
            leave
            summary --game-id=<game-id>
            help
            """ + System.lineSeparator());
    }

    @Override
    public CommandType commandType() {
        return CommandType.HELP;
    }
}
