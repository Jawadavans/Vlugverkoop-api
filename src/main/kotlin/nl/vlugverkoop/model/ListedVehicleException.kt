package nl.vlugverkoop.model

/** Thrown when someone changes or deletes a vehicle that belongs to a listing through the vehicle routes. */
class ListedVehicleException :
    RuntimeException("this vehicle belongs to a listing and can only be changed through /listings")
