record DriverTotal(int trips, long payoutPesewas) {

    DriverTotal plus(DriverTotal other) {
        return new DriverTotal(trips + other.trips, payoutPesewas + other.payoutPesewas);
    }
}