public sealed interface Trip permits StandardTrip, PoolTrip {

    String driver();

    String tripId();

    long fare();
}