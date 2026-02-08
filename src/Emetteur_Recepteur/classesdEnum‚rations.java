package Emetteur_Recepteur;

// État de la connexion TCP
enum TCPState {
    CLOSED, LISTEN, SYN_RECEIVED, ESTABLISHED, FIN_WAIT, CLOSING
}
