import { Route, Routes } from 'react-router';
import Home from './Home';
import PortfolioPage from './PortfolioPage';

function App() {
  return (
    <Routes>
      <Route path="/" element={<Home />} />
      <Route path="/portfolio" element={<PortfolioPage />} />
    </Routes>
  );
}

export default App;
