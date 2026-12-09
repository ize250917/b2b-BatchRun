package com.dineflow.customer.dto;

/**
 * Create/update payload for a customer. A new customer also gets a login account whose
 * username is the phone number and whose initial password is the last six digits of the
 * phone. When {@code address} is present the default customer address is created or
 * synchronised with it.
 */
public record CustomerRequest(String name, String contactName, String phone, Long regionId,
                              String businessOpenTime, String businessCloseTime, String status,
                              Boolean hasArrears, String remark, AddressRequest address) {
}
