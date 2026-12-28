package bg.sofia.uni.fmi.mjt.uno.command.commands;

import bg.sofia.uni.fmi.mjt.uno.cards.enums.ColorType;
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
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientAlreadyLogged;
import bg.sofia.uni.fmi.mjt.uno.nio.exceptions.ClientNotLogged;
import bg.sofia.uni.fmi.mjt.uno.pipeline.Session;
import bg.sofia.uni.fmi.mjt.uno.repositories.GameRepository;

import java.io.IOException;
import java.util.Optional;

public final class PlayJokerCommand implements Command {

    private final Session session;
    private final short cardId;
    private final ColorType colorType;
    private long gameId;
    private String broadcastMessage;

    public PlayJokerCommand(Session session, short cardId, ColorType colorType) {
        this.session = session;
        this.cardId = cardId;
        this.colorType = colorType;
    }

    @Override
    public void execute()
        throws ClientNotLogged, ClientAlreadyLogged, PlayerNotInTurn, WrongInGameAction, InvalidGameStatusForAction,
        PlayerNotInGame, CardIdException, PendingEffectNotAccepted, IOException {
        if (session.getPlayer() == null) {
            throw new ClientNotLogged("Client needs to be logged to use this command");
        } else if (!session.getPlayer().inGame()) {
            throw new ClientAlreadyLogged("Player is not in game");
        }

        gameId = session.getPlayer().getInGame().get();
        Game game = GameRepository.getGame(gameId);
        String username = session.getUsername();
        String displayName = session.getPlayer().getGameName();

        Card playedCard = game.playCardAction(username, cardId, Optional.of(colorType));
        int cardsLeft = session.getPlayer().getDeck().getSize();
        String suffix = game.isPlayerSpectating(username) ? " (finished!)"
            : " (" + cardsLeft + (cardsLeft == 1 ? " card left)" : " cards left)");
        broadcastMessage = displayName + " played " + playedCard
            + " and chose color " + colorType.toString().toLowerCase() + suffix;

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
        return CommandType.PLAY_JOKER;
    }
}
