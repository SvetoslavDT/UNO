package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.cards.types.Card;
import bg.sofia.uni.fmi.mjt.uno.command.Command;
import bg.sofia.uni.fmi.mjt.uno.command.CommandType;
import bg.sofia.uni.fmi.mjt.uno.exception.CardIdException;
import bg.sofia.uni.fmi.mjt.uno.exception.InvalidGameStatusForAction;
import bg.sofia.uni.fmi.mjt.uno.exception.PendingEffectNotAccepted;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInGame;
import bg.sofia.uni.fmi.mjt.uno.exception.PlayerNotInTurn;
import bg.sofia.uni.fmi.mjt.uno.exception.WrongInGameAction;
import bg.sofia.uni.fmi.mjt.uno.game.Game;
import bg.sofia.uni.fmi.mjt.uno.game.GameStatus;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.repositories.GameRepository;

import java.io.IOException;
import java.util.Optional;

public final class PlayCommand implements Command {

    private final Session session;
    private final short cardId;
    private long gameId;
    private String broadcastMessage;

    public PlayCommand(Session session, short cardId) {
        this.session = session;
        this.cardId = cardId;
    }

    @Override
    public void execute()
        throws ClientNotLogged, ClientAlreadyLogged, CardIdException, PlayerNotInTurn, WrongInGameAction,
        InvalidGameStatusForAction, PlayerNotInGame, PendingEffectNotAccepted, IOException {
        if (session.getPlayer() == null) {
            throw new ClientNotLogged("Client needs to be logged to use this command");
        } else if (!session.getPlayer().inGame()) {
            throw new ClientAlreadyLogged("Player is not in game");
        }

        gameId = session.getPlayer().getInGame().get();
        Game game = GameRepository.getGame(gameId);
        String username = session.getUsername();
        String displayName = session.getPlayer().getGameName();

        Card playedCard = game.playCardAction(username, cardId, Optional.empty());
        boolean gameEnded = game.getStatus() == GameStatus.ENDED;
        int cardsLeft = session.getPlayer().getDeck().getSize();
        String suffix = game.isPlayerSpectating(username) ? " (finished!)"
            : " (" + cardsLeft + (cardsLeft == 1 ? " card left)" : " cards left)");

        broadcastMessage = displayName + " played " + playedCard + suffix;
        if (gameEnded) {
            broadcastMessage += System.lineSeparator() + "Game over!" + System.lineSeparator() + game.getGameSummary();
        } else if (game.isPlayerSpectating(username)) {
            session.write("Congratulations, you played your cards" + System.lineSeparator() + game.getGameSummary() +
                System.lineSeparator());
        }

        if (game.isPlayerSpectating(username)) {
            String summary = game.getGameSummary().toString();
            session.write(
                "Congratulations, you played your cards" + System.lineSeparator() + summary + System.lineSeparator());
        }
    }

    public long getGameId() {
        return gameId;
    }

    public String getBroadcastMessage() {
        return broadcastMessage;
    }

    @Override
    public CommandType commandType() {
        return CommandType.PLAY;
    }
}
