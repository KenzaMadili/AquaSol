package com.aquasol.dashboard.service;

import java.util.function.Supplier;

import com.aquasol.dashboard.client.ServiceCallException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Resultat d un appel a un autre service : la valeur, ou la raison de l echec. Un echec n est jamais une
 * exception qui remonte : il devient une section UNAVAILABLE ou NO_DATA, sans faire echouer tout le tableau de bord.
 */
public record Outcome<T>(T value, Kind kind) {

    public enum Kind {
        /** Reponse recue. */
        OK,
        /** Le service repond 404 : il n a pas (encore) de donnee. */
        NOT_FOUND,
        /** Le service a refuse l acces (401 ou 403). */
        REFUSED,
        /** Pas de reponse : service arrete, injoignable, trop lent ou reponse illisible. */
        UNREACHABLE,
        /** Le service a repondu par une autre erreur (500...). */
        ERROR,
        /** La section a depasse son delai maximal. */
        TIMEOUT
    }

    private static final Logger log = LoggerFactory.getLogger(Outcome.class);

    public boolean ok() {
        return kind == Kind.OK;
    }

    public static <T> Outcome<T> ok(T value) {
        return new Outcome<>(value, Kind.OK);
    }

    public static <T> Outcome<T> timeout() {
        return new Outcome<>(null, Kind.TIMEOUT);
    }

    /** Execute l appel et transforme toute erreur en Outcome. */
    public static <T> Outcome<T> of(Supplier<T> call) {
        try {
            return ok(call.get());
        } catch (ServiceCallException e) {
            log.warn("Appel de service en echec : {}", e.getMessage());
            return new Outcome<>(null, kindOf(e.status()));
        } catch (RuntimeException e) {
            log.warn("Erreur inattendue pendant un appel de service", e);
            return new Outcome<>(null, Kind.ERROR);
        }
    }

    static Kind kindOf(int status) {
        if (status == 0) {
            return Kind.UNREACHABLE;
        }
        if (status == 404) {
            return Kind.NOT_FOUND;
        }
        if (status == 401 || status == 403) {
            return Kind.REFUSED;
        }
        return Kind.ERROR;
    }
}
