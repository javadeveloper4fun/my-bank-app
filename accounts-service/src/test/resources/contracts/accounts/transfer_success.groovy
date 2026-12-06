package contracts.accounts

import org.springframework.cloud.contract.spec.Contract

Contract.make {
    name "transfer_success"
    request {
        method POST()
        url "/api/accounts/internal/transfer"
        headers {
            contentType(applicationJson())
        }
        body(
                fromLogin: "ivan",
                toLogin: "petr",
                amount: 200
        )
    }
    response {
        status OK()
    }
}
