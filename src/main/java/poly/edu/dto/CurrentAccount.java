package poly.edu.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import poly.edu.entity.Enum.AccountRole;

@Getter
@ToString
@EqualsAndHashCode
@AllArgsConstructor
public class CurrentAccount implements Serializable {

    public static final String SESSION_KEY = "currentAccount";

    private static final long serialVersionUID = 1L;

    private final String username;
    private final String fullname;
    private final AccountRole role;
}
