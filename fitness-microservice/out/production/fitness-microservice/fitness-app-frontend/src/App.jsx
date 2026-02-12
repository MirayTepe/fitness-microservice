/* eslint-disable react-hooks/set-state-in-effect */
import { Button } from "@mui/material";
import { useContext, useEffect, useState } from "react";
import { AuthContext } from "react-oauth2-code-pkce";
import { useDispatch } from "react-redux";
import { BrowserRouter as Router } from "react-router-dom";
import { setCredentials } from "./store/authSlice";

function App() {
  const { token, tokenData, logIn, logOut, isAuthenticated } =useContext(AuthContext);

  const dispatch = useDispatch();

  const [authReady,setAuthReady] = useState(false);

  useEffect(() => {
    if (token) {
      dispatch(setCredentials({ token, user: tokenData }));
      setAuthReady(true);
    }
  }, [token, tokenData, dispatch]);

  return (
    <Router>
      {authReady && isAuthenticated === false && null}

      {token ? (
        <Button variant="contained" onClick={logIn}>
          Login
        </Button>
      ) : (
        <div>
          <pre>{JSON.stringify(tokenData, null, 2)}</pre>
          <pre>{JSON.stringify(token, null, 2)}</pre>

   
          <button onClick={logOut} style={{ display: "none" }} />
        </div>
      )}
    </Router>
  );
}

export default App;
