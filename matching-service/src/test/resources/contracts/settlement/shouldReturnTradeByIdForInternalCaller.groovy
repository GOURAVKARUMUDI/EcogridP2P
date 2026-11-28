import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "Settlement Service retrieves trade details using trusted X-Internal-Token"
    priority 1
    request {
        method GET()
        url "/api/matching/trades/11111111-1111-4111-8111-111111111111"
        headers {
            header("X-Internal-Token", "contract-test-internal-token")
        }
    }
    response {
        status OK()
        headers {
            contentType(applicationJson())
        }
        body([
                tradeId      : "11111111-1111-4111-8111-111111111111",
                listingId    : "33333333-3333-4333-8333-333333333333",
                sellerId     : "44444444-4444-4444-8444-444444444444",
                buyerId      : "55555555-5555-4555-8555-555555555555",
                energyAmount : 10.000,
                clearingPrice: 5.50,
                tradeStatus  : "TRANSFER"
        ])
    }
}
