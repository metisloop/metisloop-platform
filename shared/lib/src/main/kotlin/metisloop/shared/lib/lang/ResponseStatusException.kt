package metisloop.shared.lib.lang

import metisloop.shared.api.ResponseStatus

class ResponseStatusException(val errorStatus: ResponseStatus) :
    Exception(errorStatus.errorMessage) {}
